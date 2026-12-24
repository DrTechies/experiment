package com.ps5;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Runs PSO1 bytecode. A program can only reach the calls the Host gives it. */
public final class Vm {
    public interface Host { Object call(int id, Object[] args); }
    private record Func(String name, int args, int locals, int[] code) {}

    private final Object[] consts, globals;
    private final Func[] funcs;
    private final Host host;
    public int budget;

    public Vm(byte[] program, Host host) throws IOException {
        this.host = host;
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(program));
        if (in.readInt() != 0x50534F31) throw new IOException("Not compiled PS5 code");
        consts = new Object[in.readUnsignedShort()];
        for (int i = 0; i < consts.length; i++) {
            consts[i] = in.readByte() == 0 ? (Object) in.readDouble() : readUtf8(in);
        }
        globals = new Object[in.readUnsignedShort()];
        Arrays.fill(globals, 0.0);
        funcs = new Func[in.readUnsignedShort()];
        for (int i = 0; i < funcs.length; i++) {
            String name = readUtf8(in);
            int args = in.readUnsignedByte(), locals = in.readUnsignedByte(), length = in.readInt();
            if (length < 0 || length > 200_000) throw new IOException("Program is too big");
            int[] code = new int[length];
            for (int j = 0; j < length; j++) code[j] = in.readInt();
            funcs[i] = new Func(name, args, locals, code);
        }
    }

    private static String readUtf8(DataInputStream in) throws IOException {
        int length = in.readUnsignedShort();
        byte[] bytes = in.readNBytes(length);
        if (bytes.length != length) throw new EOFException("Truncated PSO1 string");
        return new String(bytes, StandardCharsets.UTF_8);
    }

    public int find(String name) {
        for (int i = 0; i < funcs.length; i++) if (funcs[i].name.equals(name)) return i;
        return -1;
    }

    public Object run(int function, Object... args) { return run(function, args, 0); }

    private Object run(int function, Object[] args, int depth) {
        if (depth > 64) throw new IllegalStateException("functions nested too deeply");
        if (function < 0 || function >= funcs.length) throw new IllegalStateException("function not found");
        Func f = funcs[function];
        if (args.length != f.args) throw new IllegalStateException("wrong number of function arguments");
        Object[] local = new Object[Math.max(f.locals, args.length)], stack = new Object[64];
        Arrays.fill(local, 0.0);
        System.arraycopy(args, 0, local, 0, args.length);
        int sp = 0;
        for (int pc = 0; pc < f.code.length;) {
            if (--budget < 0) throw new IllegalStateException("instruction limit");
            int op = f.code[pc++], arg = f.code[pc++];
            switch (op) {
                case 0 -> stack[sp++] = consts[arg];
                case 1 -> stack[sp++] = globals[arg];
                case 2 -> globals[arg] = stack[--sp];
                case 3 -> stack[sp++] = local[arg];
                case 4 -> local[arg] = stack[--sp];
                case 5 -> {
                    Object b = stack[--sp], a = stack[--sp];
                    if (a instanceof String || b instanceof String) {
                        String s = text(a) + text(b);
                        if (s.length() > 2000) throw new IllegalStateException("text is too long");
                        stack[sp++] = s;
                    } else stack[sp++] = num(a) + num(b);
                }
                case 6, 7, 8, 9, 10 -> {
                    double b = num(stack[--sp]), a = num(stack[--sp]);
                    stack[sp++] = op == 6 ? a - b : op == 7 ? a * b
                            : op == 8 ? a / b : op == 9 ? Math.floor(a / b)
                            : a - Math.floor(a / b) * b;
                }
                case 11 -> stack[sp - 1] = -num(stack[sp - 1]);
                case 12 -> stack[sp - 1] = truth(stack[sp - 1]) ? 0.0 : 1.0;
                case 13, 14 -> {
                    Object b = stack[--sp], a = stack[--sp];
                    stack[sp++] = a.equals(b) == (op == 13) ? 1.0 : 0.0;
                }
                case 15, 16, 17, 18 -> {
                    double b = num(stack[--sp]), a = num(stack[--sp]);
                    stack[sp++] = (op == 15 ? a < b : op == 16 ? a <= b
                            : op == 17 ? a > b : a >= b) ? 1.0 : 0.0;
                }
                case 19 -> pc = arg;
                case 20 -> { if (!truth(stack[--sp])) pc = arg; }
                case 21 -> {
                    Object[] pass = new Object[funcs[arg].args];
                    sp -= pass.length;
                    System.arraycopy(stack, sp, pass, 0, pass.length);
                    stack[sp++] = run(arg, pass, depth + 1);
                }
                case 22 -> {
                    Object[] pass = new Object[arg % 16];
                    sp -= pass.length;
                    System.arraycopy(stack, sp, pass, 0, pass.length);
                    stack[sp++] = host.call(arg / 16, pass);
                }
                case 23 -> { return stack[--sp]; }
                case 24 -> sp--;
                case 25 -> { stack[sp] = stack[sp - 1]; sp++; }
                default -> throw new IllegalStateException("bad instruction");
            }
            if (sp < 0 || sp > stack.length) throw new IllegalStateException("stack limit");
        }
        return 0.0;
    }

    static double num(Object o) {
        if (o instanceof Double d) return d;
        throw new IllegalStateException("expected a number");
    }

    static String text(Object o) {
        if (o instanceof Double d) return d == Math.floor(d) ? Long.toString(d.longValue()) : d.toString();
        return (String) o;
    }

    private static boolean truth(Object o) {
        return o instanceof Double d ? d != 0 : !((String) o).isEmpty();
    }
}
