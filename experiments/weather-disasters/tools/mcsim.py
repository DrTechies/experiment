#!/usr/bin/env python3
"""Tiny /fill + /setblock simulator. Usage: python mcsim.py build.mlmc [outdir]
World: 128x128 stone floor (y=7) around 8 8 8. ~ is relative to 8 8 8."""
import sys, re, os, zlib
import numpy as np
from PIL import Image

O = (8, 8, 8)
LO, HI = 8 - 64, 8 + 63
LIMIT = 32768
COLORS = {"stone":(125,125,125),"grass_block":(95,150,60),"quartz":(232,228,220),"smooth_quartz":(236,233,226),
 "stone_brick":(120,120,122),"dark_oak":(70,46,24),"spruce":(112,82,48),"oak":(165,132,80),"glass":(165,215,235),
 "red":(165,40,35),"white":(235,235,235),"blue":(50,65,150),"bookshelf":(125,90,55),"glowstone":(240,200,110),
 "lantern":(245,180,80),"leaves":(55,115,40),"water":(55,105,210),"gold":(245,205,60),"crafting":(140,95,55),
 "chest":(160,110,40),"furnace":(90,90,90),"poppy":(215,40,40),"gravel":(140,132,128),
 "bricks":(150,85,70),"brick_slab":(150,85,70),"terracotta":(205,180,165),"light_blue":(110,165,215),"yellow":(225,190,50),"lime":(120,190,40),
 "green":(75,110,35),"brown":(110,70,40),"cyan":(30,135,145),"white_carpet":(235,235,235),"warped":(45,130,125),"birch":(200,185,130),
 "cherry":(230,160,185),"sandstone":(220,208,160),"andesite":(135,137,137),"diorite":(200,200,202),"iron":(215,215,215),"hay":(200,165,35),
 "pumpkin":(210,120,25),"melon":(110,150,40),"barrel":(130,95,55),"log":(105,80,48),"candle":(235,215,160),"potted":(150,90,60),
 "sea_lantern":(195,230,220),"cake":(245,235,225),"campfire":(235,120,30),"dandelion":(245,215,40),"deepslate":(70,70,78),"obsidian":(30,20,45),"copper":(190,110,80),"redstone":(190,40,30),"piston":(160,140,100),"lever":(110,100,90),"dirt":(130,95,65),"cauldron":(70,70,70),"allium":(180,120,210),
 "cornflower":(80,110,220),"oxeye":(235,235,215),"azure":(215,225,230),"azalea":(100,140,50)}

def texture(name):
    if name in ("lantern","iron_chain") : pass
    key = max((k for k in COLORS if k in name), key=len, default="stone")
    rng = np.random.default_rng(zlib.crc32(name.encode()))
    t = np.array(COLORS[key], float) + rng.integers(-12, 13, (16,16,1))
    if "planks" in name or "stairs" in name or "slab" in name: t[3::4] *= .75
    if "brick" in name: t[7::8] *= .7; t[:,7::8] *= .8
    if "glass" in name: t[[0,15]] = 245; t[:,[0,15]] = 245
    if "bookshelf" in name:
        for x in range(1,15,2): t[2:7,x] = rng.integers(40,200,3); t[9:14,x] = rng.integers(40,200,3)
    return np.clip(t,0,255).astype(np.uint8)

def coord(tok, i):
    v = O[i] + int(tok[1:] or 0) if tok.startswith("~") else int(tok)
    return v

def run(path):
    world = {(x,7,z):"stone" for x in range(LO,HI+1) for z in range(LO,HI+1)}
    errors = []
    def put(p, b):
        if b.split("[")[0].replace("minecraft:","") == "air": world.pop(p, None)
        else: world[p] = b.replace("minecraft:","")
    for n, line in enumerate(open(path), 1):
        s = line.strip()
        if not s or s.startswith("#"): continue
        a = re.sub(r"^/?execute at \S+ run ", "", s).lstrip("/").split()
        try:
            if a[0] in ("tp", "summon", "kill", "item"): continue
            if a[0] == "setblock":
                p = tuple(coord(a[1+i], i) for i in range(3)); q = p; block, mode = a[4], "replace"; rest = []
            elif a[0] == "fill":
                p = tuple(coord(a[1+i], i) for i in range(3)); q = tuple(coord(a[4+i], i) for i in range(3))
                block = a[7]; mode = a[8] if len(a) > 8 else "replace"; rest = a[9:]
            else: raise ValueError("unsupported command")
            lo = [min(u,v) for u,v in zip(p,q)]; hi = [max(u,v) for u,v in zip(p,q)]
            vol = np.prod([h-l+1 for l,h in zip(lo,hi)])
            if vol > LIMIT: raise ValueError(f"{vol} blocks is over the {LIMIT} limit")
            if lo[0] < LO or hi[0] > HI or lo[2] < LO or hi[2] > HI: raise ValueError("outside the 128x128 world")
            for x in range(lo[0],hi[0]+1):
              for y in range(lo[1],hi[1]+1):
                for z in range(lo[2],hi[2]+1):
                    edge = any(v in (l,h) for v,l,h in zip((x,y,z),lo,hi))
                    k = (x,y,z)
                    if mode == "keep" and k in world: continue
                    if mode == "outline" and not edge: continue
                    if mode == "hollow" and not edge: put(k,"air"); continue
                    if mode == "replace" and rest and world.get(k,"air").split("[")[0] != rest[0].replace("minecraft:",""): continue
                    put(k, block)
        except Exception as e:
            errors.append(f"line {n}: {e}: {s}")
    return world, errors

def boxes(b):
    """block -> list of (x0,y0,z0,x1,y1,z1) in block units"""
    name = b.split("[")[0]; st = dict(re.findall(r"(\w+)=(\w+)", b))
    if name.endswith("_stairs"):
        top = st.get("half") == "top"
        base = (0,.5,0,1,1,1) if top else (0,0,0,1,.5,1)
        y0, y1 = (0,.5) if top else (.5,1)
        f = st.get("facing","north")
        x0,z0,x1,z1 = {"north":(0,0,1,.5),"south":(0,.5,1,1),"west":(0,0,.5,1),"east":(.5,0,1,1)}[f]
        return [base,(x0,y0,z0,x1,y1,z1)]
    if name.endswith("_slab"): return [(0,.5,0,1,1,1) if st.get("type")=="top" else (0,0,0,1,.5,1)]
    if name.endswith("_bed"): return [(0,0,0,1,.56,1)]
    if name.endswith("_carpet"): return [(0,0,0,1,.07,1)]
    if name.endswith("_door"): return [(0,0,.81,1,1,1)]
    if name in ("light",): return []
    if name in ("poppy","dandelion","allium","cornflower","oxeye_daisy","azure_bluet"): return [(.3,0,.3,.7,.6,.7)]
    if name.startswith("potted_") or name=="flower_pot": return [(.3,0,.3,.7,.55,.7)]
    if name.endswith("_fence") or name.endswith("_wall") or name in ("iron_bars","glass_pane"): return [(.35,0,.35,.65,1,.65)]
    if name=="iron_chain": return [(.45,0,.45,.55,1,.55)]
    if name=="candle": return [(.35,0,.35,.65,.4,.65)]
    if name.endswith("_button"): return [(.8,.35,.35,1,.65,.65)]
    if name=="campfire": return [(0,0,0,1,.45,1)]
    if name.endswith("_trapdoor"):
        if st.get("open")=="true": return [{"east":(0,0,0,.19,1,1),"west":(.81,0,0,1,1,1),"south":(0,0,0,1,1,.19),"north":(0,0,.81,1,1,1)}[st.get("facing","north")]]
        return [(0,.81,0,1,1,1)] if st.get("half")=="top" else [(0,0,0,1,.19,1)]
    if name == "lantern": return [(.3,.35,.3,.7,.9,.7)] if st.get("hanging")=="true" else [(.3,0,.3,.7,.55,.7)]
    return [(0,0,0,1,1,1)]

def render(world, out, yaw=35, pitch=32, ymax=999, crop=None, size=1400):
    ya, pi = np.radians(yaw), np.radians(pitch)
    fwd = np.array([-np.sin(ya)*np.cos(pi), -np.sin(pi), -np.cos(ya)*np.cos(pi)])
    right = np.array([np.cos(ya), 0, -np.sin(ya)]); up = np.cross(right, fwd)
    vis = {k:v for k,v in world.items() if k[1] <= ymax and (not crop or (crop[0]<=k[0]-8<=crop[1] and crop[2]<=k[2]-8<=crop[3]))}
    full = {k for k,v in vis.items() if boxes(v)==[(0,0,0,1,1,1)] and "glass" not in v}
    faces = []; cache = {}
    for k,b in vis.items():
        bx = boxes(b)
        for x0,y0,z0,x1,y1,z1 in bx:
            d = (x1-x0, y1-y0, z1-z0)
            for ax in range(3):
                for side in (0,1):
                    nrm = np.zeros(3); nrm[ax] = 1 if side else -1
                    if nrm @ fwd >= -1e-9: continue
                    nb = tuple(k[i] + int(nrm[i]) for i in range(3))
                    if nb in full and (x0,y0,z0,x1,y1,z1)[ax+3*side] in (0,1): continue
                    u, v = [i for i in range(3) if i != ax]
                    if ax == 0: u, v = 2, 1
                    o = np.array([k[0]+x0,k[1]+y0,k[2]+z0], float)
                    if side: o[ax] += d[ax]
                    eu = np.zeros(3); eu[u] = d[u]; ev = np.zeros(3); ev[v] = d[v]
                    faces.append((o,eu,ev,b.split("[")[0],(.8,.62)[ax==0] if ax!=1 else 1.0))
    P = lambda p: np.array([p@right, -(p@up)])
    pts = np.array([P(o+a+c) for o,eu,ev,_,_ in faces for a in (0*eu,eu) for c in (0*ev,ev)])
    mn, mx = pts.min(0), pts.max(0); sc = (size-20)/(mx-mn).max()
    W, H = ((mx-mn)*sc).astype(int) + 20
    img = np.full((H,W,3), (150,190,240), np.uint8); zb = np.full((H,W), 1e18)
    for o,eu,ev,name,shade in faces:
        p0 = (P(o)-mn)*sc+10; a = P(eu)*sc; c = P(ev)*sc
        det = a[0]*c[1]-a[1]*c[0]
        if abs(det) < 1e-6: continue
        q = np.array([p0, p0+a, p0+c, p0+a+c])
        x0,y0 = np.floor(q.min(0)).astype(int).clip(0); x1,y1 = np.ceil(q.max(0)).astype(int)+1
        x1, y1 = min(x1,W), min(y1,H)
        X,Y = np.meshgrid(np.arange(x0,x1)+.5-p0[0], np.arange(y0,y1)+.5-p0[1])
        s = (X*c[1]-Y*c[0])/det; t = (a[0]*Y-a[1]*X)/det
        z = o@fwd + s*(eu@fwd) + t*(ev@fwd)
        m = (s>=-.01)&(s<=1.01)&(t>=-.01)&(t<=1.01)&(z<zb[y0:y1,x0:x1])
        if name not in cache: cache[name] = texture(name)
        tu = (s*15.99).clip(0,15).astype(int); tv = (15-(t*15.99)).clip(0,15).astype(int)
        img[y0:y1,x0:x1][m] = (cache[name][tv[m],tu[m]]*shade).astype(np.uint8)
        zb[y0:y1,x0:x1][m] = z[m]
    Image.fromarray(img).save(out)

if __name__ == "__main__":
    world, errors = run(sys.argv[1]); out = sys.argv[2] if len(sys.argv) > 2 else "shots"
    os.makedirs(out, exist_ok=True)
    print(len(errors), "errors"); print("\n".join(errors[:20]))
    render(world, f"{out}/front.png", yaw=25, pitch=32, size=1600)
    render(world, f"{out}/back.png", yaw=215, pitch=35)
    render(world, f"{out}/upstairs.png", yaw=20, pitch=58, ymax=8+22, crop=(-20,20,-44,-18), size=1600)
    render(world, f"{out}/ground.png", yaw=20, pitch=58, ymax=8+15, crop=(-20,20,-44,-18), size=1600)
