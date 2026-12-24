"""Compiler for PSC game code and PSL2 shaders: Python-like source -> PSO1 bytecode."""
import ast
import struct

OPS = "CONST LOADG STOREG LOADL STOREL ADD SUB MUL DIV IDIV MOD NEG NOT EQ NE LT LE GT GE JMP JZ CALL SYS RET POP DUP".split()
O = {name: index for index, name in enumerate(OPS)}
SYS = {name: index for index, name in enumerate(
    "rect text shader down save saved rand sin cos abs min max floor str num".split())}
BIN = {ast.Add: "ADD", ast.Sub: "SUB", ast.Mult: "MUL", ast.Div: "DIV",
       ast.FloorDiv: "IDIV", ast.Mod: "MOD"}
CMP = {ast.Eq: "EQ", ast.NotEq: "NE", ast.Lt: "LT", ast.LtE: "LE",
       ast.Gt: "GT", ast.GtE: "GE"}


def compile_source(source, name):
    tree = ast.parse(source, name)
    consts, globals_ = [], {}
    defs = [node for node in tree.body if isinstance(node, ast.FunctionDef)]
    top = [node for node in tree.body if not isinstance(node, ast.FunctionDef)]
    for node in ast.walk(ast.Module(body=top, type_ignores=[])):
        if isinstance(node, ast.Name) and isinstance(node.ctx, ast.Store):
            globals_.setdefault(node.id, len(globals_))
    index = {definition.name: i + 1 for i, definition in enumerate(defs)}

    def const(value):
        key = (type(value), value)
        for i, existing in enumerate(consts):
            if (type(existing), existing) == key:
                return i
        consts.append(value)
        return len(consts) - 1

    def function(args, body):
        code, local = [], {arg: i for i, arg in enumerate(args)}

        def emit(op, arg=0):
            code.extend((O[op], arg))
            return len(code) - 1

        def var(name, store):
            if name in globals_:
                emit("STOREG" if store else "LOADG", globals_[name])
            else:
                if store:
                    local.setdefault(name, len(local))
                if name not in local:
                    fail(None, f"'{name}' is used before it is set")
                emit("STOREL" if store else "LOADL", local[name])

        def fail(node, why):
            raise SyntaxError(f"{name} line {getattr(node, 'lineno', '?')}: {why}")

        def expr(value):
            if isinstance(value, ast.Constant) and isinstance(value.value, (int, float, str)):
                emit("CONST", const(value.value if isinstance(value.value, str) else float(value.value)))
            elif isinstance(value, ast.Name):
                var(value.id, False)
            elif isinstance(value, ast.BinOp) and type(value.op) in BIN:
                expr(value.left)
                expr(value.right)
                emit(BIN[type(value.op)])
            elif isinstance(value, ast.UnaryOp) and isinstance(value.op, (ast.USub, ast.Not)):
                expr(value.operand)
                emit("NEG" if isinstance(value.op, ast.USub) else "NOT")
            elif isinstance(value, ast.Compare) and len(value.ops) == 1 and type(value.ops[0]) in CMP:
                expr(value.left)
                expr(value.comparators[0])
                emit(CMP[type(value.ops[0])])
            elif isinstance(value, ast.BoolOp):
                ends = []
                expr(value.values[0])
                for sub in value.values[1:]:
                    emit("DUP")
                    if isinstance(value.op, ast.Or):
                        emit("NOT")
                    ends.append(emit("JZ"))
                    emit("POP")
                    expr(sub)
                for jump in ends:
                    code[jump] = len(code)
            elif isinstance(value, ast.Call) and isinstance(value.func, ast.Name) and not value.keywords:
                for argument in value.args:
                    expr(argument)
                fn = value.func.id
                if fn in index:
                    if len(value.args) != len(defs[index[fn] - 1].args.args):
                        fail(value, f"wrong number of values for {fn}")
                    emit("CALL", index[fn])
                elif fn in SYS:
                    emit("SYS", SYS[fn] * 16 + len(value.args))
                else:
                    fail(value, f"unknown function {fn}")
            else:
                fail(value, "that is not part of this language")

        def block(statements, loop):
            for statement in statements:
                if isinstance(statement, ast.Assign) and len(statement.targets) == 1 and isinstance(statement.targets[0], ast.Name):
                    expr(statement.value)
                    var(statement.targets[0].id, True)
                elif isinstance(statement, ast.AugAssign) and isinstance(statement.target, ast.Name) and type(statement.op) in BIN:
                    var(statement.target.id, False)
                    expr(statement.value)
                    emit(BIN[type(statement.op)])
                    var(statement.target.id, True)
                elif isinstance(statement, ast.Expr):
                    expr(statement.value)
                    emit("POP")
                elif isinstance(statement, ast.If):
                    expr(statement.test)
                    skip = emit("JZ")
                    block(statement.body, loop)
                    end = emit("JMP")
                    code[skip] = len(code)
                    block(statement.orelse, loop)
                    code[end] = len(code)
                elif isinstance(statement, ast.While) and not statement.orelse:
                    start = len(code)
                    expr(statement.test)
                    done = emit("JZ")
                    breaks = []
                    block(statement.body, (start, breaks))
                    emit("JMP", start)
                    for jump in [done, *breaks]:
                        code[jump] = len(code)
                elif isinstance(statement, ast.Break) and loop:
                    loop[1].append(emit("JMP"))
                elif isinstance(statement, ast.Return):
                    expr(statement.value) if statement.value else emit("CONST", const(0.0))
                    emit("RET")
                elif not isinstance(statement, (ast.Pass, ast.Global)):
                    fail(statement, "that is not part of this language")

        block(body, None)
        emit("CONST", const(0.0))
        emit("RET")
        return len(args), len(local), code

    funcs = [("<start>", *function([], top))]
    funcs += [(definition.name,
               *function([arg.arg for arg in definition.args.args], definition.body))
              for definition in defs]

    def encoded_text(value):
        data = value.encode("utf-8")
        if len(data) > 65535:
            raise ValueError("A string in the program is too long")
        return struct.pack(">H", len(data)) + data

    out = b"PSO1" + struct.pack(">H", len(consts))
    for value in consts:
        out += b"\x01" + encoded_text(value) if isinstance(value, str) else b"\x00" + struct.pack(">d", value)
    out += struct.pack(">HH", len(globals_), len(funcs))
    for fname, nargs, nlocals, code in funcs:
        out += encoded_text(fname) + struct.pack(">BBI", nargs, nlocals, len(code))
        out += struct.pack(f">{len(code)}i", *code)
    return out


def compile_file(source_path, output_path):
    source_path = str(source_path)
    with open(source_path, "r", encoding="utf-8") as source_file:
        data = compile_source(source_file.read(), source_path)
    with open(output_path, "wb") as output_file:
        output_file.write(data)
