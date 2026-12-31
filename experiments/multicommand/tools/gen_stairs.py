"""Writes examples/Stairs.mlmc: a hidden staircase to nowhere with an arrow trap."""
import os
def r(v): return "~" if v == 0 else f"~{v:g}"
def pos(p, o=(0,0,0)): return " ".join(r(a-b) for a, b in zip(p, o))
L = []
def f(a, b, block): L.append(f"fill {pos(a)} {pos(b)} {block}")
def s(p, block): L.append(f"setblock {pos(p)} {block}")

f((-9,0,-17), (9,12,-1), "air")
f((-9,-4,-17), (9,-2,1), "stone")
f((-9,-1,-17), (9,-1,1), "grass_block")
# the lookout at the top: the whole reward is one flower
f((-3,4,-14), (3,4,-10), "stone_bricks")
for x in (-3,3):
    for z in (-14,-10): f((x,0,z), (x,3,z), "stone_brick_wall")
f((-3,5,-14), (3,5,-14), "oak_fence"); f((-3,5,-13), (-3,5,-10), "oak_fence"); f((3,5,-13), (3,5,-10), "oak_fence")
s((0,5,-12), "potted_dandelion")

# dispenser walls on both sides, loaded with the strongest harming arrows that make sense
arrow = 'id:"minecraft:tipped_arrow",count:64,components:{"minecraft:potion_contents":{custom_effects:[{id:"minecraft:instant_damage",amplifier:5,duration:1}]}}'
items = ",".join("{Slot:%db,%s}" % (i, arrow) for i in range(9))
for x in (-7,-6,-5,-4,-3,3,4,5,6,7):
    for y in range(4):
        if (x, y) in ((3,1), (4,1), (3,0), (3,2)): s((x,y,-4), "chiseled_stone_bricks")   # a button powers its block, so no dispenser may touch it
        else: s((x,y,-4), "dispenser[facing=south]{Items:[%s]}" % items)
s((3,1,-3), "oak_button[face=wall,facing=south]")

for c in ("scoreboard objectives add hs dummy", "scoreboard players set #s hs 0", "scoreboard players set #t hs 0",
          "scoreboard players set #arrow hs 0", "scoreboard players set #four hs 4"):
    L.append(c)

def brain(at):
    """The chain of commands, written relative to the command block that runs each one."""
    button = f"if block {pos((3,1,-3), at)} oak_button[powered=true]"
    near = f"positioned {pos((3.5,1.5,-2.9), at)}"
    # selectors cannot take ~ in x/y/z, so move there first and give only the box size
    top = f"positioned {pos((-3,5,-14), at)}", "@a[dx=6,dy=4,dz=4]"
    climb = f"positioned {pos((-3,2,-14), at)}", "@a[dx=6,dy=7,dz=9]"
    steps = [(pos((-1,k,-5-k), at), pos((1,k,-5-k), at)) for k in range(5)]
    redstone = [f"{pos((-7,0,-5), at)} {pos((-3,3,-5), at)}", f"{pos((3,0,-5), at)} {pos((7,3,-5), at)}"]
    return [
        # 0-3: was the button shot with a bow?
        f"execute align xyz if score #arrow hs matches 0 {button} {near} if entity @e[type=arrow,distance=..1.2] run scoreboard players set #arrow hs 1",
        f"execute align xyz if score #arrow hs matches 1 if score #t hs matches 0 {top[0]} unless entity {top[1]} run scoreboard players set #t hs 40",
        f"execute align xyz if score #arrow hs matches 1 {near} run kill @e[type=arrow,distance=..1.2]",
        "execute if score #arrow hs matches 1 run scoreboard players set #arrow hs 2",
        # 4-5: a normal click opens the stairs
        f"execute if score #arrow hs matches 0 if score #s hs matches 0 {button} run scoreboard players set #s hs 1",
        f"execute unless block {pos((3,1,-3), at)} oak_button[powered=true] run scoreboard players set #arrow hs 0",
    ], steps, redstone, top, climb

def commands():
    cmds = []
    def at(): return (-9 + len(cmds), -3, -2)
    for i in range(6): cmds.append(brain(at())[0][i])
    for k in range(5):
        a, b = brain(at())[1][k]; cmds.append(f"execute if score #s hs matches 1..2 run fill {a} {b} stone_brick_stairs[facing=north]")
    cmds.append(f"execute align xyz if score #s hs matches 1 {brain(at())[3][0]} if entity {brain(at())[3][1]} run scoreboard players set #s hs 2")
    cmds.append(f"execute align xyz if score #s hs matches 2 {brain(at())[4][0]} unless entity {brain(at())[4][1]} run scoreboard players set #s hs 3")
    for k in range(5):
        a, b = brain(at())[1][k]; cmds.append(f"execute if score #s hs matches 3 run fill {a} {b} air")
    cmds.append("execute if score #s hs matches 3 run scoreboard players set #s hs 0")
    # the trap: pulse redstone behind the dispensers every 4 ticks for 2 seconds
    cmds.append("scoreboard players operation #p hs = #t hs")
    cmds.append("scoreboard players operation #p hs %= #four hs")
    for i in range(2): cmds.append(f"execute if score #t hs matches 1.. if score #p hs matches 2.. run fill {brain(at())[2][i]} redstone_block")
    for i in range(2): cmds.append(f"execute unless score #p hs matches 2.. run fill {brain(at())[2][i]} air")
    cmds.append("execute if score #t hs matches 1.. run scoreboard players remove #t hs 1")
    return cmds

cmds = commands()
# chain blocks first, the repeating block that drives them last
for i in range(len(cmds)-1, -1, -1):
    kind = "repeating_command_block" if i == 0 else "chain_command_block"
    s((-9+i,-3,-2), '%s[facing=east]{Command:"%s",auto:1b,TrackOutput:0b}' % (kind, cmds[i]))
assert -9+len(cmds) <= 30

A = "@e[type=marker,tag=mlmc_anchor,sort=nearest,limit=1]"
out = ["# Hidden staircase. Stand on flat ground: it is built north of you. Needs command blocks.",
       '/summon marker ~ ~ ~ {Tags:["mlmc_anchor"]}']
out += [f"/execute at {A} run {c}" if c.startswith(("fill","setblock")) else "/" + c for c in L]
out += ["/kill @e[type=marker,tag=mlmc_anchor]"]
open(os.path.join(os.path.dirname(__file__), "../examples/Stairs.mlmc"), "w").write("\n".join(out)+"\n")
print(len(out), "lines,", len(cmds), "command blocks")
