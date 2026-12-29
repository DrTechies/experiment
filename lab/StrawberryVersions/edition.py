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
# textures switch themselves on the first time they are made, from the title screen only
hd = "src/main/java/potato/HdTextures.java"
screen = "client.screen" if tuple(int(n) for n in mc.split(".")[:2]) < (26, 2) else "client.gui.screen()"
sub(hd, "    private static void generate() {", "    private static volatile boolean switchOn;\n\n    private static void generate() {")
sub(hd, '            message = "Strawberry: " + made', '            switchOn = true;\n            message = "Strawberry: " + made')
sub(hd, "            if (message != null && client.player != null) {", f"""            if (switchOn && {screen} instanceof net.minecraft.client.gui.screens.TitleScreen) {{
                switchOn = false;
                var packs = client.getResourcePackRepository();
                packs.reload();
                if (packs.addPack("file/Strawberry-HD")) client.options.updateResourcePacks(packs);
            }}
            if (message != null && client.player != null) {{""")
sub(hd, " Turn on Strawberry-HD in Options > Resource Packs.", " They switch on by themselves at the title screen.")

src = "src/main/java/potato/"

def textures(size):
    sub(src + "HdTextures.java", 'size=256\\n', f'size={size}\\n')
    sub(src + "HdTextures.java", 'getProperty("size", "256")', f'getProperty("size", "{size}")')

def modrinth(project):
    url = (f"https://api.modrinth.com/v2/project/{project}/version?loaders=%5B%22fabric%22%5D"
           f"&game_versions=%5B%22{mc}%22%5D")
    request = urllib.request.Request(url, headers={"User-Agent": "DrTechies/experiment strawberry build"})
    found = json.load(urllib.request.urlopen(request))
    assert found, f"no {project} for {mc}"
    return next((v for v in found if v["version_type"] == "release"), found[0])

def api(path):
    request = urllib.request.Request("https://api.modrinth.com/v2/" + path,
                                     headers={"User-Agent": "DrTechies/experiment strawberry build"})
    return json.load(urllib.request.urlopen(request))

def matching_iris():
    listed = api(f"project/iris/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%22{mc}%22%5D")
    for iris in sorted(listed, key=lambda v: v["version_type"] != "release"):
        for dep in iris["dependencies"]:
            if dep.get("version_id"):
                sodium = api("version/" + dep["version_id"])
                if sodium["loaders"] and "fabric" in sodium["loaders"] and mc in sodium["game_versions"]:
                    return iris, sodium
    raise SystemExit(f"no Iris with a matching Sodium for {mc}")

def needs(*mods):
    """Makes the jar require these mods, and puts them in the test game."""
    if "iris" in mods:
        iris, sodium = matching_iris()
        found = {"sodium": sodium, "iris": iris}
    else:
        found = {m: modrinth(m) for m in mods}
    data = json.loads(meta.read_text())
    for m in mods:
        data["depends"][m] = "*"
    meta.write_text(json.dumps(data, indent=2))
    with open(root / "build.gradle", "a") as f:
        f.write('\nrepositories { maven { url = "https://api.modrinth.com/maven"; content { includeGroup "maven.modrinth" } } }\n')
        f.write("dependencies {\n" + "".join(f'    runtimeOnly "maven.modrinth:{m}:{v["id"]}"\n' for m, v in found.items()) + "}\n")

if edition == "2.6.1":
    textures(128)
    needs("sodium", "iris")

if edition == "2.6.2":
    textures(64)
    needs("sodium")
    hair = src + "HairAndHands.java"
    # no fingers, in either view
    sub(hair, "for (int side = -1; side <= 1; side += 2) {", "for (int side = 2; side < 2; side += 2) {")
    sub(hair, "boolean right, boolean slim) {\n", "boolean right, boolean slim) {\n        if (WHITE != null) return;\n")
    # half the strands, each twice as wide
    text = (root / hair).read_text()
    a, b = text.index("    private static void drawHair"), text.index("    /** Four two-part fingers")
    body = text[a:b].replace("+= 0.55f", "+= 1.1f").replace("+ 0.55f", "+ 1.1f").replace("+ 0.58f", "+ 1.12f").replace("+ 0.56f", "+ 1.11f")
    # the back hair is drawn on its own so that it can swing
    body = body.replace("Look look) {", "Look look, boolean back) {", 1)
    body = body.replace("        // top: many", "        float backEnd = look.longHair() ? 5.0f : -1.6f;\n        if (back) {\n"
        "            for (float x = -4.5f; x < 4.4f; x += 1.1f)\n"
        "                box(at, buffer, light, x, -8.3f, 4.05f, x + 1.11f, backEnd + r.nextFloat() * 1.2f, 4.55f + r.nextFloat() * 0.25f, shade(hair, r));\n"
        "            return;\n        }\n        // top: many")
    body = body.replace(", backEnd = longHair ? 5.0f : -1.6f;", ";")
    cut = body.index("        for (float x = -4.5f; x < 4.4f; x += 1.1f)\n            box(at, buffer, light, x, -8.3f, 4.05f")
    body = body[:cut] + "    }\n\n"
    text = text[:a] + body + text[b:]
    old = "collector.submitCustomGeometry(pose, RenderTypes.armorCutoutNoCull(WHITE), (at, buffer) -> drawHair(at, buffer, light, look));"
    assert old in text
    text = text.replace(old, """collector.submitCustomGeometry(pose, RenderTypes.armorCutoutNoCull(WHITE), (at, buffer) -> drawHair(at, buffer, light, look, false));
            // trails behind when walking, bounces with each step and stirs a little when still
            float walk = Math.min(1, state.walkAnimationSpeed);
            float swing = walk * 0.55f + (float) Math.sin(state.walkAnimationPos * 1.3f) * walk * 0.14f
                    + (float) Math.sin(state.ageInTicks * 0.09f) * 0.04f + 0.02f;
            collector.submitCustomGeometry(pose, RenderTypes.armorCutoutNoCull(WHITE), (at, buffer) -> {
                lean = (float) Math.tan(swing);
                drawHair(at, buffer, light, look, true);
                lean = 0;
            });""")
    lines = "            Vector3f p = at.pose().transformPosition(c[i * 3], c[i * 3 + 1], c[i * 3 + 2], new Vector3f());"
    assert lines in text
    text = text.replace(lines, "            float trail = Math.max(0, c[i * 3 + 1] + 8.3f / 16) * lean; // further from the crown, further back\n"
                        "            Vector3f p = at.pose().transformPosition(c[i * 3], c[i * 3 + 1], c[i * 3 + 2] + trail, new Vector3f());")
    text = text.replace("    private static void drawHair", "    private static float lean;\n\n    private static void drawHair", 1)
    (root / hair).write_text(text)
    # fewer drops
    sub(src + "Fluid.java", "MAX_DROPS = 3200", "MAX_DROPS = 1400")
    fluid = root / (src + "Fluid.java")
    fluid.write_text(fluid.read_text().replace("1900", "800"))
    sub(src + "BloodFx.java", "MAX_DROPS = 1600, MAX_STAINS = 700", "MAX_DROPS = 800, MAX_STAINS = 350")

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

if release >= (26, 4):
    fluid = root / (src + "Fluid.java")
    fluid.write_text(fluid.read_text().replace("LevelRenderContext", "LevelSubmitContext"))
    sub(src + "NotchedLog.java", "import net.minecraft.world.level.block.SoundType;",
        "import net.minecraft.world.level.block.sounds.BlockSoundSets;")
    sub(src + "NotchedLog.java", "sound(SoundType.WOOD)", "sound(BlockSoundSets.WOOD)")
    sub(src + "Punch.java",
        "level.playSound(null, pos, state.getSoundType().getHitSound(), SoundSource.BLOCKS, power, 0.8f);",
        "state.getSounds(level).hitSound().ifPresent(s -> level.playSound(null, pos, s.value(), SoundSource.BLOCKS, power, 0.8f));")
    sub(src + "Weight.java", "SpawnEggItem.getType(stack)", "net.minecraft.world.item.component.TypedEntityData.getType(stack)")
    sub(src + "DeathFade.java", "extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {",
        "extractRenderState(GuiGraphicsExtractor g) {\n            float delta = 0;")
    mixin = root / (src + "mixin/ChargeMixin.java")
    mixin.write_text(mixin.read_text().replace('"renderPlayerArm"', '"submitPlayerArm"'))
    # skins are no longer kept readable after upload, so read each one as it arrives
    hair = root / (src + "HairAndHands.java")
    text = hair.read_text().replace("import net.minecraft.client.renderer.texture.DynamicTexture;\n", "")
    a = text.index("            if (Minecraft.getInstance().getTextureManager().getTexture(id) instanceof DynamicTexture")
    b = text.index("                var resource = Minecraft.getInstance().getResourceManager()", a)
    text = text[:a] + "            {\n" + text[b:]
    text = text.replace("    private static Look look(Identifier id) {",
        """    public static void learn(Identifier id, NativeImage skinImage) {
        if (auto) LOOKS.put(id, read(skinImage));
    }

    private static Look look(Identifier id) {""")
    # a built-in skin that is not found yet must not be remembered over one learned later
    hair.write_text(text)
    (root / (src + "mixin/SkinMixin.java")).write_text("""package potato.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.core.ClientAsset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SkinTextureDownloader.class)
public class SkinMixin {
    @Inject(method = "registerTextureInManager", at = @At("HEAD"))
    private void strawberry$learnSkin(ClientAsset.Texture asset, NativeImage image, CallbackInfoReturnable<?> ci) {
        potato.HairAndHands.learn(asset.texturePath(), image);
    }
}
""")
    sub("src/main/resources/strawberry.mixins.json", '"HandMixin", ', '"HandMixin", "SkinMixin", ')

if release < (26, 2):
    sub(src + "mixin/WeatherMixin.java", "ClientLevel level, float partial,",
        "net.minecraft.world.level.Level level, int ticks, float partial,")
if release < (26, 3):
    # loot conditions were keyed "condition" before 26.3
    sub("src/main/resources/data/storm/predicate/thunder.json", '"type":', '"condition":')
if release >= (26, 4):
    sub(src + "mixin/HandMixin.java", 'method = "renderHand"', 'method = "submitHand"')

if mc == "26.1.2" and edition in ("2.6.1", "2.6.2"):
    # this Sodium cannot draw the test tool's off-screen screenshot; play the same scenes without taking any
    screens = root / "src/gametest/java/test/Screens.java"
    screens.write_text(re.sub(r"context\.takeScreenshot\([^;]*\);", "context.waitTicks(5);", screens.read_text()))

print((root / "gradle.properties").read_text())
