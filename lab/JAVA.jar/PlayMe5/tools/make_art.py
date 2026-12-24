"""python make_art.py picture.png icon.psgi | thumbnail.thu | image.psng (requires Pillow)."""
import struct
import sys
import zlib
from pathlib import Path
from PIL import Image

if len(sys.argv) != 3:
    raise SystemExit("Usage: python make_art.py input-image output.psgi|.thu|.psng")

source, output = sys.argv[1], Path(sys.argv[2])
extension = output.suffix.lower()
magic = {".psgi": b"PSGI", ".thu": b"PTHU", ".psng": b"PSNG"}.get(extension)
if magic is None:
    raise SystemExit("Output must end in .psgi, .thu or .psng")

limit = 128 if extension == ".psgi" or output.stem.lower() == "icon" else 1028
image = Image.open(source).convert("RGBA")
image.thumbnail((limit, limit), Image.Resampling.LANCZOS)
output.write_bytes(magic + b"\\x01" + struct.pack(">II", *image.size) + zlib.compress(image.tobytes(), 9))
print("Made", output, "%dx%d" % image.size)
