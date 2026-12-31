"""Writes examples/mansion.mlmc. All positions are relative to where the player stands."""
import os
L = []
def r(v): return "~" if v == 0 else f"~{v}"
def f(x1,y1,z1,x2,y2,z2,b,m=""):
    x1,x2 = sorted((x1,x2)); y1,y2 = sorted((y1,y2)); z1,z2 = sorted((z1,z2))
    vol = (x2-x1+1)*(y2-y1+1)*(z2-z1+1)
    if vol > 32000:  # /fill has a block limit, so split big boxes
        mid = (y1+y2)//2
        if mid < y2 and y2 > y1: f(x1,y1,z1,x2,mid,z2,b,m); f(x1,mid+1,z1,x2,y2,z2,b,m); return
    L.append(f"fill {r(x1)} {r(y1)} {r(z1)} {r(x2)} {r(y2)} {r(z2)} {b}{' '+m if m else ''}")
def s(x,y,z,b,m=""): f(x,y,z,x,y,z,b,m)
def stair(x,y,z,wood,facing,half="bottom"): s(x,y,z,f"{wood}_stairs[facing={facing},half={half}]")
# chairs: facing = the side the backrest is on
def chair(x,y,z,back,wood="spruce"): stair(x,y,z,wood,back)
def table(x,y,z,top="white_carpet"): s(x,y,z,"oak_fence"); s(x,y+1,z,top)
def pot(x,y,z,p): s(x,y,z,"potted_"+p)
def hang(x,y,z,drop=1):  # chain + lantern under a ceiling at y
    for i in range(1,drop): s(x,y-i,z,"iron_chain")
    s(x,y-drop,z,"lantern[hanging=true]")
def chandelier(x,y,z):
    s(x,y-1,z,"iron_chain")
    f(x-1,y-2,z,x+1,y-2,z,"oak_fence"); f(x,y-2,z-1,x,y-2,z+1,"oak_fence")
    for dx,dz in ((1,0),(-1,0),(0,1),(0,-1),(0,0)): s(x+dx,y-3,z+dz,"lantern[hanging=true]")
def bed(x1,x2,y,z,color):  # head against the north side
    f(x1,y,z,x2,y,z,f"{color}_bed[facing=north,part=head]")
    f(x1,y,z+1,x2,y,z+1,f"{color}_bed[facing=north,part=foot]")
def tree(x,y,z,h=6,kind="oak"):
    f(x-2,y+h-2,z-2,x+2,y+h-1,z+2,f"{kind}_leaves[persistent=true]")
    f(x-1,y+h,z-1,x+1,y+h,z+1,f"{kind}_leaves[persistent=true]")
    f(x,y+h+1,z,x,y+h+1,z,f"{kind}_leaves[persistent=true]")
    f(x,y,z,x,y+h-1,z,f"{kind}_log")
def lamppost(x,y,z):
    f(x,y,z,x,y+2,z,"dark_oak_fence"); s(x,y+3,z,"lantern")

# ---------- clear the plot, then the hill ----------
for y in range(0,45,5): f(-47,y,-61,47,y+4,-1,"air")
for i in range(12):
    hw, z1, z2 = 47-i, -61+i, -1-i
    f(-hw,i,z1+3,hw,i,z2-3,"grass_block"); f(-hw+3,i,z1,hw-3,i,z2,"grass_block")
# front staircase with side walls and lamps
for i in range(12):
    z = -1-i
    f(-3,i+1,z,3,i+4,z,"air")
    f(-3,i,z,3,i,z,"stone_brick_stairs[facing=north]")
    for x in (-4,4):
        f(x,0,z,x,i,z,"stone_bricks"); s(x,i+1,z,"stone_brick_wall")
        if i % 3 == 1: s(x,i+2,z,"lantern")

# ---------- shell ----------
f(-20,11,-44,20,11,-18,"stone_bricks"); f(-19,11,-43,19,11,-19,"spruce_planks")
for y0 in (12,19):
    for a in ((-20,-44,20,-44),(-20,-18,20,-18),(-20,-44,-20,-18),(20,-44,20,-18)):
        f(a[0],y0,a[1],a[2],y0+5,a[3],"smooth_quartz")
f(-20,18,-44,20,18,-18,"oak_planks"); f(-20,25,-44,20,25,-18,"oak_planks")
for y in (11,18,25):   # stone bands round the outside
    f(-20,y,-44,20,y,-44,"stone_bricks"); f(-20,y,-18,20,y,-18,"stone_bricks")
    f(-20,y,-44,-20,y,-18,"stone_bricks"); f(20,y,-44,20,y,-18,"stone_bricks")
for x in (-20,-12,-7,6,11,20):
    for z in (-44,-18): f(x,12,z,x,24,z,"stripped_dark_oak_log")
for x in (-20,20):
    for z in (-37,-31,-24): f(x,12,z,x,24,z,"stripped_dark_oak_log")
# windows with flower boxes and shutters
for y in (13,20):
    for a in (-18,-15,-10,8,13,16):
        for z,out,face in ((-44,-45,"north"),(-18,-17,"south")):
            f(a,y,z,a+1,y+2,z,"glass")
            f(a,y-1,out,a+1,y-1,out,f"spruce_trapdoor[facing={face},half=top,open=false]")
    f(-3,y,-44,2,y+2,-44,"glass")
    for z in (-42,-35,-29,-22):
        for x in (-20,20): f(x,y,z,x,y+2,z+1,"glass")
# roof, chimneys, dormer windows
for k in range(16):
    x1,x2,z1,z2,y = -22+k, 22-k, -46+k, -16-k, 26+k
    if z1 >= z2: f(x1,y,z1,x2,y,z1,"dark_oak_slab"); break
    f(x1,y,z1,x2,y,z1,"dark_oak_stairs[facing=south]"); f(x1,y,z2,x2,y,z2,"dark_oak_stairs[facing=north]")
    f(x1,y,z1+1,x1,y,z2-1,"dark_oak_stairs[facing=east]"); f(x2,y,z1+1,x2,y,z2-1,"dark_oak_stairs[facing=west]")
for x in (-15,13):
    f(x,28,-39,x+2,39,-37,"bricks"); f(x,40,-39,x+2,40,-37,"stone_brick_slab")
for x in (-13,-1,11):
    f(x,27,-20,x+2,29,-18,"smooth_quartz"); f(x+1,27,-18,x+1,28,-18,"glass")
    f(x,30,-21,x+2,30,-17,"dark_oak_slab")

# ---------- entrance, portico and balcony ----------
f(-1,12,-18,0,14,-18,"air")
for x,h in ((-1,"left"),(0,"right")):
    for half,y in (("lower",12),("upper",13)): s(x,y,-18,f"dark_oak_door[facing=north,half={half},hinge={h}]")
f(-1,14,-18,0,14,-18,"glass")
f(-6,11,-17,5,11,-13,"smooth_quartz")
for x in (-6,-3,2,5): f(x,12,-13,x,17,-13,"quartz_pillar")
f(-6,18,-17,5,18,-13,"smooth_quartz")
f(-6,19,-13,5,19,-13,"dark_oak_fence")
for x in (-6,5): f(x,19,-17,x,19,-14,"dark_oak_fence"); s(x,20,-13,"lantern")
f(-1,19,-18,0,21,-18,"air")
for x,h in ((-1,"left"),(0,"right")):
    for half,y in (("lower",19),("upper",20)): s(x,y,-18,f"dark_oak_door[facing=north,half={half},hinge={h}]")
pot(-5,19,-17,"azalea_bush"); pot(4,19,-17,"azalea_bush")
chair(-4,19,-15,"west"); table(-3,19,-15); chair(-2,19,-15,"east")
for x in (-5,4): s(x,12,-17,"barrel[facing=up]"); s(x,13,-17,"lantern")

# ---------- inner walls and doorways ----------
for y0 in (12,19):
    for x in (-7,6):
        f(x,y0,-43,x,y0+5,-19,"white_terracotta"); f(x,y0,-43,x,y0,-19,"stripped_oak_log[axis=z]")
        for z in (-40,-25): f(x,y0,z,x,y0+2,z+1,"air")
    for x1,x2 in ((-19,-8),(7,19)):
        f(x1,y0,-31,x2,y0+5,-31,"white_terracotta"); f(x1,y0,-31,x2,y0,-31,"stripped_oak_log[axis=x]")

# ---------- ground floor: hall with grand staircase ----------
f(-6,11,-43,5,11,-19,"polished_andesite")
for z in range(-42,-19,4):
    for x in (-4,3): s(x,11,z,"polished_diorite")
f(-2,12,-27,1,12,-19,"red_carpet")
f(-2,18,-33,1,18,-28,"air")
for i in range(7):
    y,z = 12+i, -28-i
    if i: f(-2,12,z,1,y-1,z,"spruce_planks")
    f(-2,y,z,1,y,z,"oak_stairs[facing=north]")
chandelier(-1,18,-22); chandelier(0,18,-39)
for x in (-6,5):
    for z in (-43,-35,-28,-19): f(x,12,z,x,17,z,"quartz_pillar")
for x,p in ((-5,"blue_orchid"),(4,"allium")): pot(x,12,-20,p); pot(x,12,-42,"fern")
# back of hall: piano and seating
f(-3,12,-43,2,12,-43,"note_block"); f(-3,13,-43,2,13,-43,"dark_oak_slab")
chair(-1,12,-41,"south","dark_oak"); chair(0,12,-41,"south","dark_oak")
s(-5,12,-37,"bookshelf"); pot(-5,13,-37,"dandelion"); s(4,12,-37,"bookshelf"); pot(4,13,-37,"poppy")

# ---------- ground floor left back: library ----------
f(-19,12,-43,-8,16,-43,"bookshelf"); f(-19,12,-42,-19,16,-32,"bookshelf","keep")
f(-8,12,-36,-8,16,-32,"bookshelf"); f(-18,12,-32,-13,14,-32,"bookshelf")
f(-17,12,-40,-10,12,-34,"green_carpet")
s(-14,12,-37,"enchanting_table")
s(-11,12,-37,"lectern[facing=west]")
for z in (-39,-35): chair(-17,12,z,"west","oak"); table(-16,12,z,"brown_carpet"); s(-17,12,z-1,"bookshelf"); s(-17,13,z-1,"lantern")
s(-9,12,-41,"cartography_table"); s(-10,12,-41,"loom"); pot(-9,13,-41,"oak_sapling")
chandelier(-14,18,-37)

# ---------- ground floor left front: living room ----------
f(-17,12,-28,-10,12,-21,"white_carpet")
f(-19,12,-27,-19,17,-23,"bricks"); f(-19,12,-26,-19,13,-24,"air")
for z in (-26,-25,-24): s(-19,12,z,"campfire[facing=east]")
f(-18,12,-26,-18,13,-24,"iron_bars")
f(-18,14,-27,-18,14,-23,"brick_slab[type=top]")
for z,p in ((-27,"cactus"),(-23,"bamboo")): pot(-18,15,z,p)
for z in (-27,-26,-25,-24,-23): chair(-12,12,z,"east","warped")
for x in (-15,-14,-13): chair(x,12,-21,"south","warped"); chair(x,12,-29,"north","warped")
for z in (-26,-25,-24): s(-15,12,z,"spruce_slab[type=top]")
s(-15,13,-25,"candle[candles=4,lit=true]")
s(-8,12,-30,"jukebox"); pot(-8,13,-30,"red_mushroom"); s(-8,12,-19,"bookshelf"); pot(-8,13,-19,"white_tulip")
s(-18,12,-20,"flowering_azalea"); s(-18,12,-30,"flowering_azalea")
chandelier(-14,18,-25)

# ---------- ground floor right back: dining room ----------
f(9,12,-40,16,12,-34,"red_carpet")
f(12,12,-40,13,12,-34,"dark_oak_slab[type=top]")
for z in range(-39,-34,2): chair(11,12,z,"west"); chair(14,12,z,"east")
for x in (12,13): chair(x,12,-41,"north"); chair(x,12,-33,"south")
for z in (-39,-37,-35): s(12,13,z,"candle[candles=3,lit=true]"); s(13,13,z-0,"cake" if z==-37 else "flower_pot")
for x in (8,9,10,15,16,17): s(x,12,-43,"barrel[facing=up]")
for x,p in ((8,"oxeye_daisy"),(10,"cornflower"),(15,"pink_tulip"),(17,"azure_bluet")): pot(x,13,-43,p)
s(19,12,-43,"flowering_azalea"); s(19,12,-32,"flowering_azalea")
chandelier(12,18,-37)

# ---------- ground floor right front: kitchen ----------
for x in range(7,20):
    for z in range(-30,-18):
        if (x+z) % 2: s(x,11,z,"smooth_quartz")
for z,b in zip(range(-30,-22),("smoker[facing=west]","furnace[facing=west]","blast_furnace[facing=west]","crafting_table",
                               "water_cauldron[level=3]","water_cauldron[level=3]","barrel[facing=up]","barrel[facing=up]")):
    s(19,12,z,b)
f(19,15,-30,19,15,-23,"spruce_trapdoor[facing=west,half=top]")
for z in (-22,-21,-20): s(19,12,z,"chest[facing=west]")
f(19,12,-19,19,14,-19,"iron_block")
f(12,12,-27,13,12,-23,"polished_andesite")
pot(12,13,-27,"dandelion"); s(13,13,-25,"cake"); s(12,13,-23,"candle[candles=2,lit=true]")
for z in (-26,-24): chair(10,12,z,"west","oak")
f(8,12,-30,11,13,-30,"barrel[facing=south]"); s(8,12,-19,"composter"); s(9,12,-19,"hay_block"); s(10,12,-19,"pumpkin"); s(11,12,-19,"melon")
for x in (10,16):
    for z in (-28,-22): hang(x,18,z,2)

# ---------- upstairs hall: landing lounge ----------
f(-3,19,-33,-3,19,-27,"dark_oak_fence"); f(2,19,-33,2,19,-27,"dark_oak_fence"); f(-2,19,-27,1,19,-27,"dark_oak_fence")
for x in (-3,2): s(x,20,-27,"lantern"); s(x,20,-33,"lantern")
f(-4,19,-43,3,19,-36,"cyan_carpet")
for x in (-3,-2,-1,0,1,2): chair(x,19,-42,"north","dark_oak")
for z in (-40,-39): chair(-4,19,z,"west","dark_oak"); chair(3,19,z,"east","dark_oak")
for x in (-1,0): s(x,19,-39,"spruce_slab[type=top]")
s(0,20,-39,"candle[candles=4,lit=true]")
for x,p in ((-6,"fern"),(5,"fern")): pot(x,19,-19,p); pot(x,19,-43,"azalea_bush")
for z in (-33,-32,-31,-30): s(-6,19,z,"bookshelf"); s(5,19,z,"bookshelf")
chandelier(-1,25,-22); chandelier(0,25,-38)

# ---------- upstairs left back: master bedroom with king-sized bed ----------
f(-18,19,-42,-9,19,-34,"blue_carpet")
f(-16,19,-43,-11,21,-43,"stripped_dark_oak_log")
bed(-15,-12,19,-42,"red")
for x in (-16,-11): s(x,19,-42,"bookshelf"); s(x,20,-42,"lantern")
f(-15,19,-40,-12,19,-40,"spruce_slab")
f(-19,19,-41,-19,21,-38,"dark_oak_planks")   # wardrobe
for z in (-41,-40,-39,-38):
    for y in (19,20): s(-18,y,z,"dark_oak_trapdoor[facing=east,open=true]")
s(-9,19,-33,"chest[facing=west]"); s(-9,19,-34,"ender_chest[facing=west]")
f(-19,19,-35,-19,19,-33,"spruce_slab[type=top]"); pot(-19,20,-35,"lily_of_the_valley"); s(-19,20,-33,"candle[candles=3,lit=true]")
chair(-18,19,-34,"east","oak")
pot(-8,19,-43,"allium"); pot(-19,19,-43,"blue_orchid")
chandelier(-14,25,-37)

# ---------- upstairs left front: bathroom ----------
for x in range(-19,-7):
    for z in range(-30,-18): s(x,18,z,"smooth_quartz" if (x+z)%2 else "light_blue_terracotta")
f(-19,19,-25,-15,19,-19,"smooth_quartz"); f(-18,19,-24,-16,19,-20,"water")   # sunken-rim bath
for z in (-29,-28,-27): s(-19,19,z,"water_cauldron[level=3]")
f(-19,21,-29,-19,22,-27,"glass_pane")
stair(-8,19,-29,"quartz","east"); s(-8,20,-29,"stone_button[face=wall,facing=west]")
f(-12,19,-23,-10,19,-21,"white_carpet")
for z in (-20,-19): s(-8,19,z,"barrel[facing=up]"); s(-8,20,z,"white_carpet")
pot(-14,19,-30,"bamboo"); pot(-10,19,-30,"fern"); s(-14,19,-19,"flowering_azalea")
for x in (-17,-11):
    for z in (-28,-22): hang(x,25,z,2)

# ---------- upstairs right back: study and games room ----------
f(9,19,-41,17,19,-34,"brown_carpet")
f(7,19,-43,19,22,-43,"bookshelf"); f(8,21,-43,18,21,-43,"spruce_planks")
f(12,19,-39,14,19,-39,"dark_oak_slab[type=top]"); chair(13,19,-40,"north","oak"); s(12,20,-39,"lantern"); pot(14,20,-39,"cactus")
s(18,19,-34,"brewing_stand"); s(19,19,-34,"cartography_table"); s(19,19,-36,"smithing_table"); s(19,19,-38,"fletching_table")
s(8,19,-33,"jukebox"); s(9,19,-33,"note_block")
f(10,19,-35,11,19,-34,"green_wool"); f(10,20,-35,11,20,-34,"green_carpet")
chandelier(13,25,-37)

# ---------- upstairs right front: guest bedroom ----------
f(9,19,-28,17,19,-21,"yellow_carpet")
bed(17,18,19,-29,"light_blue"); bed(9,10,19,-29,"lime")
for x in (8,11,16,19): s(x,19,-29,"barrel[facing=up]"); s(x,20,-29,"lantern")
for x in (17,18): s(x,19,-27,"spruce_slab")
for x in (9,10): s(x,19,-27,"spruce_slab")
for z in (-22,-21,-20): s(19,19,z,"chest[facing=west]")
chair(8,19,-21,"west","oak"); table(9,19,-21); chair(10,19,-21,"east","oak")
pot(19,19,-19,"oxeye_daisy"); pot(7,19,-19,"red_tulip")
chandelier(13,25,-24)

# ---------- attic storage ----------
for x in range(-17,18,5):
    for z in (-40,-22):
        s(x,26,z,"barrel[facing=up]"); s(x+1,26,z,"hay_block"); s(x,27,z,"lantern")

# ---------- left garden: fountain, flowers, trees ----------
f(-34,11,-37,-23,11,-25,"gravel")
f(-32,12,-35,-26,12,-29,"stone_bricks","hollow"); f(-31,11,-34,-27,11,-30,"stone_bricks"); f(-31,12,-34,-27,12,-30,"water")
f(-29,12,-32,-29,14,-32,"quartz_pillar"); s(-29,15,-32,"sea_lantern")
for z in (-48,-42,-20,-15): tree(-31,12,z,6,"oak" if z%2==0 else "birch")
for i,x in enumerate(range(-34,-22,2)):
    for z,fl in ((-39,("poppy","dandelion","cornflower")),(-23,("allium","oxeye_daisy","azure_bluet"))):
        s(x,12,z,fl[i%3])
for z in (-37,-27): stair(-24,12,z,"oak","east")
for z in (-46,-33,-18): lamppost(-35,12,z); lamppost(-23,12,z-1)

# ---------- right garden: pool and patio ----------
f(23,11,-42,34,11,-22,"smooth_sandstone")
f(25,8,-39,32,10,-28,"light_blue_concrete"); f(26,9,-38,31,11,-29,"water")
for z in (-36,-31): s(28,8,z,"sea_lantern")
for x in (25,28,31): stair(x,12,-25,"birch","south"); s(x,12,-24,"white_carpet")
for x in (26,30): f(x,12,-23,x,13,-23,"oak_fence"); f(x-1,14,-24,x+1,14,-22,"red_wool")
for z in (-48,-17): tree(29,12,z,6,"cherry")
for z in (-45,-33,-19): lamppost(35,12,z); lamppost(22,12,z-2)
# hedges and flower beds along the front and back
for x1,x2 in ((-33,-8),(7,33)):
    f(x1,12,-13,x2,12,-13,"oak_leaves[persistent=true]")
    for i,x in enumerate(range(x1+1,x2,3)): s(x,12,-15,("poppy","dandelion","allium","cornflower")[i%4])
for x in range(-18,19,4): s(x,12,-47,"flowering_azalea")
f(-3,11,-12,2,11,-12,"gravel")
for x in (-9,8): lamppost(x,12,-14)

# ---------- hidden light so nothing can spawn (invisible, only in air) ----------
def lights(x1,x2,y,z1,z2,step=5):
    for x in list(range(x1,x2+1,step))+[x2]:
        for z in list(range(z1,z2+1,step))+[z2]:
            s(x,y,z,"light[level=15]","keep")
for y in (14,21):
    lights(-18,-9,y,-41,-33); lights(-18,-9,y,-29,-21); lights(-5,4,y,-41,-21)
    lights(8,18,y,-41,-33); lights(8,18,y,-29,-21)
lights(-19,19,28,-43,-19)
lights(-20,20,35,-44,-18,6)     # roof
for i in range(0,12,3):          # hill slopes
    hw,z1,z2 = 47-i,-61+i,-1-i
    for x in range(-hw,hw+1,5): s(x,i+3,z1,"light[level=15]","keep"); s(x,i+3,z2,"light[level=15]","keep")
    for z in range(z1,z2+1,5): s(-hw,i+3,z,"light[level=15]","keep"); s(hw,i+3,z,"light[level=15]","keep")
lights(-36,-23,15,-50,-12,6); lights(23,36,15,-50,-12,6)
lights(-22,22,15,-50,-46,5); lights(-22,22,15,-16,-12,5)

A = "@e[type=marker,tag=mlmc_anchor,sort=nearest,limit=1]"
out = ["# Mansion on a hill. Builds north of where you stand, at your feet level.",
       '/summon marker ~ ~ ~ {Tags:["mlmc_anchor"]}']
out += [f"/execute at {A} run {c}" for c in L]
out += ["/kill @e[type=marker,tag=mlmc_anchor]"]
open(os.path.join(os.path.dirname(__file__), "../examples/mansion.mlmc"), "w").write("\n".join(out)+"\n")
print(len(out), "lines")
