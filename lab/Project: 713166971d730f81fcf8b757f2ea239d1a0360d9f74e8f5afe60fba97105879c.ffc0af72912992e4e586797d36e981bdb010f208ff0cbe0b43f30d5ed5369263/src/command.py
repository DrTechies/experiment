#!/usr/bin/env python3
import curses, math, os, re, subprocess, json, textwrap, time
MODEL = "/opt/command/model.gguf"
LLAMA = "/usr/bin/llama-cli"

def donut(stdscr):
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
    a=b=0.0
    chars=" .:-=+*#%@"
    while True:
        h,w=stdscr.getmaxyx(); frame=[[" "] * w for _ in range(h)]
        zbuf=[[0.0]*w for _ in range(h)]
        ca,sa,cb,sb=math.cos(a),math.sin(a),math.cos(b),math.sin(b)
        for y in range(-100,101,3):
            for x in range(-100,101,3):
                xx=x/100; yy=y/100
                if xx*xx+yy*yy>1: continue
                zz=math.sqrt(1-xx*xx-yy*yy)
                # Six flat faces, selected by dominant normal component.
                for sign in (-1,1):
                    pts=[]
                    for X,Y,Z in ((sign,xx,yy), (xx,sign,yy), (xx,yy,sign)):
                        X1=X*cb-Z*sb; Z1=X*sb+Z*cb
                        Y1=Y*ca-Z1*sa; Z2=Y*sa+Z1*ca
                        d=1/(Z2+3.2); px=int(w/2+X1*d*w*.36); py=int(h/2+Y1*d*h*.72)
                        if 0<=px<w and 0<=py<h: pts.append((px,py,d))
                    for px,py,d in pts:
                        if d>zbuf[py][px]:
                            zbuf[py][px]=d
                            shade=int((xx+yy+zz+3)/6*(len(chars)-1))
                            frame[py][px]=chars[max(0,min(len(chars)-1,shade))]
        stdscr.erase()
        for y,row in enumerate(frame): stdscr.addstr(y,0,"".join(row)[:w-1])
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

def chat(stdscr):
    history=[]
    curses.echo()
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
        try: prompt=stdscr.getstr(h-3,2,max(1,w-4)).decode("utf-8","replace").strip()
        except Exception: prompt=""
        curses.noecho()
        if prompt.lower() in ("/quit","/exit"): return
        if not prompt: curses.echo(); continue
        if not os.path.isfile(MODEL):
            history.append(("Command","The Qwen GGUF model is not present in this ISO build.")); curses.echo(); continue
        full="\n".join(f"{r}: {m}" for r,m in history[-8:])+f"\nUser: {prompt}\nAssistant:"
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
    curses.wrapper(menu)
