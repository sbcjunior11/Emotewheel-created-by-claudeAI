#!/usr/bin/env python3
"""Zips ../resourcepack into CoconutMC-ResourcePack.zip (pack.mcmeta at the zip root) and prints the SHA-1."""
import hashlib, os, zipfile

root = os.path.dirname(os.path.abspath(__file__))
src = os.path.join(root, "..", "resourcepack")
out = os.path.join(root, "..", "CoconutMC-ResourcePack.zip")

with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    for base, dirs, files in os.walk(src):
        dirs.sort()
        for f in sorted(files):
            full = os.path.join(base, f)
            info = zipfile.ZipInfo(os.path.relpath(full, src).replace(os.sep, "/"), (2026, 1, 1, 0, 0, 0))  # reproducible hash
            info.compress_type = zipfile.ZIP_DEFLATED
            with open(full, "rb") as fh: z.writestr(info, fh.read())

sha1 = hashlib.sha1(open(out, "rb").read()).hexdigest()
print(f"{os.path.abspath(out)}\nSHA-1: {sha1}\nsize : {os.path.getsize(out) / 1024:.1f} KiB")
