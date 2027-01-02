import json, os, random
from PIL import Image
R='src/main/resources'
def put(path, data):
    p=f'{R}/{path}'; os.makedirs(os.path.dirname(p),exist_ok=True); json.dump(data,open(p,'w'))
def cube(x,y,z,w,h,d,uv,size=None):
    faces={f:{"uv":list(uv),"uv_size":list(size or (8,8))} for f in ('north','south','east','west','up','down')}
    if uv[0]<48:  # stone: a different patch on every face
        for i,f in enumerate(faces): faces[f]={"uv":[random.randrange(0,48-14),random.randrange(0,64-12)],"uv_size":[max(w,d),h if f not in('up','down') else d]}
    return {"origin":[x,y,z],"size":[w,h,d],"uv":faces}
random.seed(4)
rock=[cube(-6,1,-4.5,12,6,9,(0,0)),cube(-5,0,-4,10,1,8,(0,0)),cube(-5,7,-4,10,1.5,8,(0,0)),cube(-3.5,8.5,-3,6,1,6,(0,0)),
      cube(6,1.5,-3,1,4,6,(0,0)),cube(-7,2,-2.5,1,3,5,(0,0)),cube(-4,2,4.5,8,4,1,(0,0))]
def eye(cx):
    cy,z=5.5,-5.0
    return [cube(cx-2.25,cy-1.5,z,4.5,3,0.5,(48,0)),cube(cx-1.5,cy-2.25,z,3,4.5,0.5,(48,0))]
def pupil(cx): return [cube(cx-1.1,4.4,-5.35,2.2,2.2,0.35,(48,16))]
hat=[]
for i,(w,c) in enumerate([(7,(48,32)),(5.5,(48,48)),(4,(48,32)),(2.6,(48,48)),(1.4,(48,32))]):
    hat.append(cube(-w/2,9.5+i*1.6,-w/2,w,1.6,w,c))
hat.append(cube(-1,17.5,-1,2,2,2,(48,0)))
bones=[{"name":"rock","pivot":[0,0,0],"cubes":rock+eye(-2.75)+eye(2.75)},
       {"name":"pupil_left","parent":"rock","pivot":[-2.75,5.5,-5],"cubes":pupil(-2.75)},
       {"name":"pupil_right","parent":"rock","pivot":[2.75,5.5,-5],"cubes":pupil(2.75)},
       {"name":"hat","parent":"rock","pivot":[0,9.5,0],"cubes":hat}]
put('assets/petrock/geckolib/models/rock.geo.json',{"format_version":"1.12.0","minecraft:geometry":[{"description":{"identifier":"geometry.rock","texture_width":64,"texture_height":64,"visible_bounds_width":2,"visible_bounds_height":12,"visible_bounds_offset":[0,5,0]},"bones":bones}]})
put('assets/petrock/geckolib/animations/rock.animation.json',{"format_version":"1.8.0","animations":{"idle":{"loop":True,"animation_length":1}}})
os.makedirs(f'{R}/assets/petrock/textures',exist_ok=True)
for name,k in (('rock',1.0),('rock_wet',0.55)):
    random.seed(9); im=Image.new('RGBA',(64,64)); px=im.load()
    for y in range(64):
        for x in range(48):
            if x%2==0 and y%2==0: base=random.choice([104,118,126,126,134,140])
            else: base=px[x-x%2,y-y%2][3] if False else None
            if base is None: continue
            for dx in (0,1):
                for dy in (0,1):
                    j=base+random.randint(-5,5)
                    px[x+dx,y+dy]=(int(j*k),int(j*k),int((j+4)*k*(1.12 if k<1 else 1)),255)
    for y0,col in ((0,(245,245,245)),(16,(16,16,18)),(32,(214,48,60)),(48,(250,200,50))):
        for y in range(y0,y0+16):
            for x in range(48,64): px[x,y]=(*col,255)
    im.save(f'{R}/assets/petrock/textures/{name}.png')
put('assets/petrock/items/rock.json',{"model":{"type":"minecraft:special","base":"petrock:item/rock","model":{"type":"geckolib:geckolib"}}})
put('assets/petrock/models/item/rock.json',{"gui_light":"front","display":{
 "gui":{"rotation":[20,160,0],"translation":[0,-2,0],"scale":[1.1,1.1,1.1]},
 "ground":{"translation":[0,0,0],"scale":[0.6,0.6,0.6]},
 "fixed":{"rotation":[0,0,0],"translation":[0,-3,0]},
 "thirdperson_righthand":{"rotation":[0,180,0],"translation":[0,1,1],"scale":[0.7,0.7,0.7]},
 "firstperson_righthand":{"rotation":[0,165,0],"translation":[-5,3.5,0],"scale":[0.45,0.45,0.45]}}})
put('assets/petrock/items/candly_cake.json',{"model":{"type":"minecraft:model","model":"minecraft:block/candle_cake_lit"}})
put('assets/petrock/blockstates/candly_cake.json',{"variants":{"":{"model":"minecraft:block/candle_cake_lit"}}})
put('assets/petrock/lang/en_us.json',{"item.petrock.rock":"Rock","block.petrock.candly_cake":"Cand-ly Cake","entity.petrock.rock":"Rock"})
put('data/petrock/recipe/candly_cake.json',{"type":"minecraft:crafting_shapeless","ingredients":["minecraft:cake","#minecraft:candles"],"result":{"id":"petrock:candly_cake"}})
put('data/petrock/recipe/rock.json',{"type":"minecraft:crafting_shapeless","ingredients":["minecraft:stone","minecraft:ink_sac","minecraft:bone_meal"],"result":{"id":"petrock:rock"}})
put('data/petrock/loot_table/blocks/candly_cake.json',{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"petrock:candly_cake"}]}]})

# a flat Rocky for the loading screens, 64x48, pupils drawn by the game
random.seed(2)
g=Image.new('RGBA',(64,48)); p=g.load()
def inside(x,y): return ((x-32)/31.0)**4+((y-25)/23.0)**4<=1
for y in range(48):
    for x in range(64):
        if inside(x,y):
            random.seed((x//4)*97+(y//4))
            j=random.choice([112,122,130,130,140])
            if not all(inside(x+a,y+b) for a,b in ((2,0),(-2,0),(0,2),(0,-2))): j=70
            p[x,y]=(j,j,j+5,255)
        for cx in (20,44):
            d=(x-cx)**2+(y-22)**2
            if d<=100: p[x,y]=(245,245,245,255) if d<=78 else (60,60,66,255)
os.makedirs(f'{R}/assets/petrock/textures/gui',exist_ok=True); g.save(f'{R}/assets/petrock/textures/gui/rocky.png')
# a round sun with a soft halo (black adds nothing to the sky)
S=64; sun=Image.new('RGBA',(S,S)); q=sun.load()
for y in range(S):
    for x in range(S):
        d=((x-31.5)**2+(y-31.5)**2)**0.5
        if d<=15: k=d/15; q[x,y]=(255,int(252-28*k**3),int(225-105*k**2),255)
        else:
            f=max(0,1-(d-15)/16.5)**2.2*0.75
            q[x,y]=(int(255*f),int(190*f),int(80*f),255)
os.makedirs(f'{R}/assets/minecraft/textures/environment/celestial',exist_ok=True); sun.save(f'{R}/assets/minecraft/textures/environment/celestial/sun.png')
put('data/petrock/dimension/story.json',{"type":"minecraft:overworld","generator":{"type":"minecraft:flat","settings":{"biome":"minecraft:plains","layers":[{"block":"minecraft:air","height":1}],"structure_overrides":[]}}})

# Chapter 2's Rocky: four thousand years of moss
random.seed(12)
m=Image.open(f'{R}/assets/petrock/textures/rock.png').convert('RGBA'); p=m.load()
for y in range(0,64,2):
    for x in range(0,48,2):
        if random.random()<0.42:
            g=random.choice([(78,112,52),(94,130,58),(66,98,48)])
            for a in (0,1):
                for b in (0,1): p[x+a,y+b]=(*g,255)
m.save(f'{R}/assets/petrock/textures/rock_moss.png')
