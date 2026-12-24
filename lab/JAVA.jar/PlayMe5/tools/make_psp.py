"""python make_psp.py <game folder> (requires psc.py in the same folder)."""
import io
import sys
import zipfile
from pathlib import Path
from psc import compile_source

if len(sys.argv) != 2:
    raise SystemExit("Usage: python make_psp.py <game folder>")

src = Path(sys.argv[1]).resolve()
main = src / "main.psc"
if not main.is_file():
    raise SystemExit("That folder has no main.psc")

inner = io.BytesIO()
with zipfile.ZipFile(inner, "w", zipfile.ZIP_DEFLATED) as game:
    game.writestr("game.pso", compile_source(main.read_text(encoding="utf-8"), "main.psc"))
    for shader in sorted((src / "shaders").rglob("*.psl2")) if (src / "shaders").is_dir() else []:
        relative = shader.relative_to(src / "shaders")
        game.writestr(
            f"shaders/{relative.with_suffix('.pso').as_posix()}",
            compile_source(shader.read_text(encoding="utf-8"), shader.name)
        )

ini = src / "settings.ini"
settings = ini.read_text(encoding="utf-8") if ini.is_file() else f"title={src.name}\\n"
output = src.parent / f"{src.name}.psp"
with zipfile.ZipFile(output, "w", zipfile.ZIP_DEFLATED) as package:
    package.writestr("settings.ini", settings)
    package.writestr(f"{src.name}.g", inner.getvalue())
    for file in sorted(src.iterdir()):
        if file.is_file() and file.stem.lower() in ("icon", "thumbnail"):
            package.write(file, file.name.lower())
    price = src / ".cost" / "play.price"
    package.writestr(".cost/play.price",
                     price.read_text(encoding="utf-8") if price.is_file() else "Free: Free\\n")

print("Made", output)
