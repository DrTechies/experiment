"""Turns a copy of StrawberryFull into a project for an obfuscated 1.21 release.
usage: port.py <project dir> <minecraft version>"""
import json, re, sys, urllib.request
from pathlib import Path

root, mc = Path(sys.argv[1]), sys.argv[2]

def edit(file, fn):
    p = root / file
    p.write_text(fn(p.read_text()))

url = "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml"
api = [v for v in re.findall(r"<version>([^<]+)</version>", urllib.request.urlopen(url).read().decode())
       if v.endswith("+" + mc)][-1]

def props(t):
    for key, value in (("minecraft_version", mc), ("fabric_api_version", api)):
        t = re.sub(rf"(?m)^{key}=.*$", f"{key}={value}", t)
    return t
edit("gradle.properties", props)

def gradle(t):
    t = t.replace("'net.fabricmc.fabric-loom'", "'net.fabricmc.fabric-loom-remap'")
    t = t.replace('implementation "net.fabricmc', 'modImplementation "net.fabricmc')
    t = t.replace("dependencies {\n", "dependencies {\n\tmappings loom.officialMojangMappings()\n", 1)
    t = t.replace("release = 25", "release = 21").replace("VERSION_25", "VERSION_21")
    return t + '\ntasks.withType(JavaCompile).configureEach { options.compilerArgs += ["-Xmaxerrs", "2000"] }\n'
edit("build.gradle", gradle)

for f in ("strawberry.mixins.json", "roundmobs.mixins.json"):
    edit("src/main/resources/" + f, lambda t: t.replace("JAVA_25", "JAVA_21"))
edit("src/main/resources/fabric.mod.json", lambda t: t.replace('"minecraft": "26.3"', f'"minecraft": "{mc}"'))
