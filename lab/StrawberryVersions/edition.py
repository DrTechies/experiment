"""Turns a copy of StrawberryFull into one edition for one Minecraft version.
usage: edition.py <project dir> <edition> <minecraft version>"""
import json, re, sys, urllib.request
from pathlib import Path

root, edition, mc = Path(sys.argv[1]), sys.argv[2], sys.argv[3]

def sub(file, old, new):
    p = root / file
    text = p.read_text()
    assert old in text, f"{file}: cannot find {old!r}"
    p.write_text(text.replace(old, new, 1))

def fabric_api(mc):
    url = "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml"
    versions = re.findall(r"<version>([^<]+)</version>", urllib.request.urlopen(url).read().decode())
    base = ".".join(mc.split(".")[:2])
    for wanted in (mc, base):
        found = [v for v in versions if v.endswith("+" + wanted)]
        if found:
            return found[-1]
    found = [v for v in versions if "+" + base + "." in v]
    assert found, "no Fabric API for " + mc
    return found[-1]

props = (root / "gradle.properties").read_text()
for key, value in (("minecraft_version", mc), ("fabric_api_version", fabric_api(mc)), ("version", edition)):
    props = re.sub(rf"(?m)^{key}=.*$", f"{key}={value}", props)
(root / "gradle.properties").write_text(props)

meta = root / "src/main/resources/fabric.mod.json"
data = json.loads(meta.read_text().replace("${version}", edition))
data["depends"]["minecraft"] = mc
data["name"] = "Strawberry V" + edition
meta.write_text(json.dumps(data, indent=2))

if edition == "2.6.0":
    physics = "src/main/java/potato/Physics.java"
    # no cracks: trunks and glass take the same number of hits, with nothing drawn on them
    sub(physics, "if (tree && wood != null && hit < need) {", "if (false) {")
    sub(physics, "if (glass) level.destroyBlockProgress(pos.hashCode(), pos, Math.min(9, hit * 9 / need + 3));", "")
    # textures switch themselves on the first time they are made
    hd = "src/main/java/potato/HdTextures.java"
    sub(hd, "                message = null;\n",
        """                message = null;
                var packs = client.getResourcePackRepository();
                packs.reload();
                if (packs.addPack("file/Strawberry-HD")) client.options.updateResourcePacks(packs);
""")
    sub(hd, " Turn on Strawberry-HD in Options > Resource Packs.", " Switching them on now.")

# names that differ between releases
src = "src/main/java/potato/"
release = tuple(int(n) for n in mc.split(".")[:2])
if release < (26, 3):
    sub(src + "PunchClient.java",
        "swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true)",
        "swing(InteractionHand.MAIN_HAND)")
    mixin = root / (src + "mixin/ChargeMixin.java")
    mixin.write_text(mixin.read_text().replace("FirstPersonHandsAndItemsRenderer", "ItemInHandRenderer"))
if release < (26, 2):
    fade = root / (src + "DeathFade.java")
    fade.write_text(fade.read_text().replace("client.gui.screen()", "client.screen").replace("client.gui.setScreen(", "client.setScreen("))

print((root / "gradle.properties").read_text())
