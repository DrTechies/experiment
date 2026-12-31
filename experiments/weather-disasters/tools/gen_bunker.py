"""Writes examples/bunker.mlmc. Positions are relative to the player; the bunker is north of them."""
import os
L = []
def r(v): return "~" if v == 0 else f"~{v}"
def f(x1,y1,z1,x2,y2,z2,b): L.append(f"fill {r(x1)} {r(y1)} {r(z1)} {r(x2)} {r(y2)} {r(z2)} {b}")
def s(x,y,z,b): f(x,y,z,x,y,z,b)

# flat grass land under your feet
for y in range(0, 24, 4): f(-20,y,-32,20,y+3,8,"air")
f(-20,-3,-32,20,-2,8,"dirt"); f(-20,-1,-32,20,-1,8,"grass_block")

# three-layer shell: deepslate outside, obsidian hidden in the middle, polished deepslate inside
f(-8,-3,-17,8,6,-3,"deepslate_bricks")
f(-7,-2,-16,7,5,-4,"obsidian")
f(-6,-1,-15,6,4,-5,"polished_deepslate")
f(-5,0,-14,5,3,-6,"air")
f(-5,-1,-14,5,-1,-6,"spruce_planks")
# outside trim, all blocks too heavy for the tornado
for x in (-9,9):
    for z in (-18,-2): f(x,-1,z,x,7,z,"polished_deepslate"); s(x,8,z,"waxed_cut_copper")
f(-8,6,-3,8,6,-3,"waxed_cut_copper"); f(-8,6,-17,8,6,-17,"waxed_cut_copper")
f(-8,6,-16,-8,6,-4,"waxed_cut_copper"); f(8,6,-16,8,6,-4,"waxed_cut_copper")
f(-1,2,-3,1,2,-3,"waxed_cut_copper"); f(-1,0,-3,-1,1,-3,"waxed_cut_copper"); f(1,0,-3,1,1,-3,"waxed_cut_copper")

# doorway, then the piston door hidden in the middle layer
f(0,0,-5,0,1,-3,"air")
f(-1,0,-4,-1,1,-4,"deepslate_tiles")
for y in (0,1): s(-2,y,-4,"sticky_piston[facing=east]")
s(-2,1,-5,"redstone_wire[north=side,south=side,east=side,west=side]")
s(-2,0,-6,"lever[face=wall,facing=north]")

# lamps that are always on (redstone blocks hidden behind them)
for z in (-7,-10,-13):
    for x, back in ((-6,-7),(6,7)): s(back,2,z,"redstone_block"); s(x,2,z,"redstone_lamp[lit=true]")
# back wall lamps with their own light switch
for x,y in ((-1,0),(1,0),(0,1)): s(x,y,-15,"redstone_lamp")
s(0,0,-14,"lever[face=wall,facing=south]")

# two benches
f(-5,0,-12,-5,0,-8,"spruce_stairs[facing=west]")
f(5,0,-12,5,0,-8,"spruce_stairs[facing=east]")
s(-5,0,-6,"crafting_table"); s(5,0,-6,"water_cauldron[level=3]")

# chests: bread on the left, water bottles on the right
water = 'minecraft:potion[minecraft:potion_contents={potion:"minecraft:water"}] 1'
for side, item in ((-1,"minecraft:bread 64"), (1,water)):
    for dist in range(2,6):
        for y in (0,1):
            x = side*dist
            s(x,y,-14,"chest[facing=south]")
            for slot in range(27): L.append(f"item replace block {r(x)} {r(y)} ~-14 container.{slot} with {item}")

A = "@e[type=marker,tag=mlmc_anchor,sort=nearest,limit=1]"
out = ["# Storm bunker. Stand on open ground: it is built north of you. The door starts open.",
       '/summon marker ~ ~ ~ {Tags:["mlmc_anchor"]}'] + [f"/execute at {A} run {c}" for c in L] + ["/kill @e[type=marker,tag=mlmc_anchor]"]
open(os.path.join(os.path.dirname(__file__), "../examples/Bunker.mlmc"), "w").write("\n".join(out)+"\n")
print(len(out), "lines")
