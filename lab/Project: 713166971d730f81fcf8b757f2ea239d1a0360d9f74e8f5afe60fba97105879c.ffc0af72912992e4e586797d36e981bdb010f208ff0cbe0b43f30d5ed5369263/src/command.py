#!/usr/bin/env python3
import curses, math, os, re, subprocess, json, textwrap, time
MODEL = "/opt/command/model.gguf"
LLAMA = "/usr/bin/llama-cli"

def donut(stdscr):
    curses.raw()
    A=B=0.0
    while True:
        h,w=stdscr.getmaxyx(); z=[0.0]*(w*h); out=[" "]*(w*h)
        for j in range(0,628,7):
            for i in range(0,628,2):
                c,s=math.cos(i/100),math.sin(i/100); t=math.cos(j/100); q=math.sin(j/100)
                sp=math.sin(A); cp=math.cos(A); sb=math.sin(B); cb=math.cos(B)
                ring=2+t; x=ring*(cp*c+sb*sp*q)-sp* s*sb
                y=ring*(sp*c-sb*cp*q)+cp*s*sb
                zz=cb*ring*q+ s*cb
                depth=1/(zz+5); xp=int(w/2+ (w*.34)*depth*x*2); yp=int(h/2+(h*.72)*depth*y)
                if 0<=xp<w and 0<=yp<h:
                    idx=xp+yp*w; lum=int(8*((s*sp-t*cp*q)*cb-s*cp*q-sp*t))
                    if depth>z[idx]: z[idx]=depth; out[idx]=".,-~:;=!*#$@"[max(0,min(11,lum))]
        stdscr.erase()
        for y in range(h):
            stdscr.addstr(y,0,"".join(out[y*w:(y+1)*w])[:w-1])
        stdscr.refresh(); A+=.035; B+=.02
        if key_ready(stdscr): return

def key_ready(stdscr):
    stdscr.nodelay(True); k=stdscr.getch(); stdscr.nodelay(False)
    return k in (17, ord('q'), ord('Q'))

def cube(stdscr):
    curses.raw()
    a=b=0.0
    chars=" .:-=+*#%@"
    faces=[
        lambda u,v:(1,u,v), lambda u,v:(-1,u,v),
        lambda u,v:(u,1,v), lambda u,v:(u,-1,v),
        lambda u,v:(u,v,1), lambda u,v:(u,v,-1)
    ]
    while True:
        h,w=stdscr.getmaxyx()
        frame=[["░" if (x+y)%2==0 else " "] * w for y in range(h)]
        zbuf=[[0.0]*w for _ in range(h)]
        ca,sa,cb,sb=math.cos(a),math.sin(a),math.cos(b),math.sin(b)
        for face in faces:
            for ui in range(-12,13):
                for vi in range(-12,13):
                    u=ui/12; v=vi/12
                    x,y,z=face(u,v)
                    # Rotate around Y, then X.
                    x1=x*cb+z*sb; z1=-x*sb+z*cb
                    y1=y*ca-z1*sa; z2=y*sa+z1*ca
                    depth=1/(z2+4.0)
                    px=int(w/2+x1*depth*w*.72)
                    py=int(h/2+y1*depth*h*1.35)
                    if 0<=px<w and 0<=py<h and depth>zbuf[py][px]:
                        zbuf[py][px]=depth
                        light=max(0.12,min(1.0,(0.35+0.35*abs(x)+0.2*abs(y)+0.1*abs(z))))
                        shade=int(light*(len(chars)-1))
                        frame[py][px]=chars[shade]
        stdscr.erase()
        for y,row in enumerate(frame):
            try: stdscr.addstr(y,0,"".join(row)[:max(0,w-1)])
            except curses.error: pass
        stdscr.refresh(); a+=.025; b+=.019
        if key_ready(stdscr): return

def approval(stdscr, app):
    h,w=stdscr.getmaxyx(); msg=f" AI wants to open {app}.  [Y] Accept  [N] Deny "
    y=max(0,h//2); x=max(0,(w-len(msg))//2)
    stdscr.addstr(y,x,msg[:max(1,w-x-1)],curses.A_REVERSE); stdscr.refresh()
    while True:
        k=stdscr.getch()
        if k in (ord('y'),ord('Y'),25): return True
        if k in (ord('n'),ord('N'),14,17): return False

def speak(message):
    subprocess.run(["espeak-ng", message[:1200]], check=False)

def read_input(stdscr, y, x, width):
    chars=[]
    while True:
        key=stdscr.get_wch()
        if key==17 or key=="\\x11":
            return None
        if key in (10,13,"\\n","\\r"):
            return "".join(chars).strip()
        if key in (curses.KEY_BACKSPACE,127,8,"\\b","\\x7f"):
            if chars:
                chars.pop()
                stdscr.addstr(y,x," " * max(1,width))
                stdscr.addstr(y,x,"".join(chars)[-width:])
                stdscr.move(y,x+min(len(chars),width-1))
            continue
        if isinstance(key,str) and key.isprintable():
            chars.append(key)
            stdscr.addstr(y,x,"".join(chars)[-width:])
            stdscr.move(y,x+min(len(chars),width-1))

def chat(stdscr):
    curses.raw()
    history=[]
    while True:
        stdscr.erase(); h,w=stdscr.getmaxyx()
        stdscr.addstr(0,0,"COMMAND :: LOCAL LANGUAGE MODEL   |   Ctrl+Q exits")
        stdscr.addstr(2,0,"Model: Qwen GGUF" if os.path.exists(MODEL) else "Model: missing (GGUF not bundled)")
        y=4
        for role,msg in history[-max(1,(h-10)//2):]:
            for line in textwrap.wrap(role+": "+msg, max(20,w-2)):
                if y<h-4: stdscr.addstr(y,1,line[:w-2]); y+=1
        stdscr.addstr(h-3,0,"> ")
        stdscr.refresh()
        prompt=read_input(stdscr,h-3,2,max(1,w-4))
        if prompt is None or prompt.lower() in ("/quit","/exit"): return
        if not prompt: continue
        if not os.path.isfile(MODEL):
            history.append(("Command","The Qwen GGUF model is not present in this ISO build.")); continue
        system=("You are Qwen running locally inside Command OS. Answer normally and concisely. "
                "For app launch, emit one JSON object and nothing else: "
                '{"call":"tools","use":"open.app","arguments":"Spin.Donut"} or '
                '{"call":"tools","use":"open.app","arguments":"Spin.Cube"}. '
                "Only use Text.speech if the user explicitly asks for speech, using "
                '{"call":"tools","use":"Text.speech","arguments":"words to say"}. '
                "Never invent app names.")
        full=system+"\\n"+"\\n".join(f"{r}: {m}" for r,m in history[-8:])+f"\\nUser: {prompt}\\nAssistant:"
        p=subprocess.run([LLAMA,"-m",MODEL,"-p",full,"-n","220","--no-display-prompt"],capture_output=True,text=True)
        answer=p.stdout.strip() or p.stderr.strip() or "The local model returned no text."
        # Parse a single JSON tool call; normal prose is displayed unchanged.
        match=re.search(r'\{\s*"call"\s*:\s*"tools".*?\}',answer,re.S)
        if match:
            try:
                call=json.loads(match.group(0)); use=call.get("use"); arg=call.get("arguments",call.get("arguements",""))
                if use=="open.app":
                    app=str(arg).strip()
                    if app in ("Spin.Donut","Spin.Cube") and approval(stdscr,app):
                        curses.noecho(); curses.endwin(); run_app(app); return
                    answer="Application request denied." if app in ("Spin.Donut","Spin.Cube") else "Unknown application."
                elif use=="Text.speech":
                    # Only speak when the user's request explicitly asks for speech.
                    if re.search(r'\b(speak|say aloud|read aloud|voice)\b',prompt,re.I):
                        speak(str(arg)); answer="(Speech completed.)"
                    else: answer="Speech tool ignored: the user did not request spoken output."
            except Exception: answer="Invalid tool-call JSON."
        history.append(("You",prompt)); history.append(("Command",answer))
        curses.echo()

def run_app(name):
    if name=="Spin.Donut": curses.wrapper(donut)
    elif name=="Spin.Cube": curses.wrapper(cube)
    else: curses.wrapper(chat)

def menu(stdscr):
    curses.raw()  # capture Ctrl+Q instead of terminal flow control
    while True:
        stdscr.erase(); h,w=stdscr.getmaxyx()
        lines=["+--------------------------------------+","|              COMMAND                 |","|       A tiny ASCII-first CLI OS      |","+--------------------------------------+","|  1  Spin.Donut                       |","|  2  Spin.Cube                        |","|  3  Local Language Model             |","|                                      |","|  Ctrl+Q  Exit current application    |","+--------------------------------------+","|  Select 1-3                          |"]
        for i,line in enumerate(lines):
            if i<h: stdscr.addstr(i,max(0,(w-len(line))//2),line[:max(1,w-1)])
        stdscr.refresh(); k=stdscr.getch()
        if k in (ord('1'),ord('2'),ord('3')):
            run_app({"1":"Spin.Donut","2":"Spin.Cube","3":"Local Language Model"}[chr(k)])
        elif k in (17,ord('q'),ord('Q')): return

if __name__=="__main__":
    os.environ.setdefault("TERM","xterm-256color")
    boot_app=None
    try:
        cmdline=open("/proc/cmdline",encoding="utf-8").read()
        match=re.search(r"(?:^| )command_app=(menu|donut|cube|chat)(?: |$)",cmdline)
        if match and match.group(1)!="menu":
            boot_app={"donut":"Spin.Donut","cube":"Spin.Cube","chat":"Local Language Model"}[match.group(1)]
    except OSError:
        pass
    if boot_app:
        run_app(boot_app)
    curses.wrapper(menu)
