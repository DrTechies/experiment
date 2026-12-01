#!/usr/bin/env python3
"""
LAB 7d9f6832 - Quantum Flea Circus
Rebuilds this project's own source tree into a fresh timestamped zip.
Reads everything in the project folder (skipping prior .zip output) and
re-zips it, recursively, into u/.
"""
import os
import time
import zipfile


def rebuild():
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    out_dir = os.path.join(root, "u")
    os.makedirs(out_dir, exist_ok=True)
    out = os.path.join(out_dir, f"rebuilt_{int(time.time())}.zip")

    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        for dirpath, _, files in os.walk(root):
            if os.path.abspath(dirpath) == os.path.abspath(out_dir):
                continue
            for f in files:
                if f.endswith(".zip"):
                    continue
                full = os.path.join(dirpath, f)
                z.write(full, os.path.relpath(full, root))

    print(f"[LAB 7d9f6832] rebuilt source archive -> {out}")
    return out


if __name__ == "__main__":
    rebuild()
