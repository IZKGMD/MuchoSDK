#!/usr/bin/env python3
"""Inspect user-supplied APKs without executing or redistributing game code."""
import argparse
import hashlib
import json
import pathlib
import re
import shutil
import subprocess
import tempfile
import zipfile

def inspect(apk):
    symbols = dict(re.findall(r'\{"([^"]+)", "(_ZN[^"]+)"\}',
        (pathlib.Path(__file__).resolve().parents[1] / "native/src/cocos.cpp").read_text()))
    report = []
    with zipfile.ZipFile(apk) as archive:
        for entry in archive.infolist():
            parts = entry.filename.split("/")
            if len(parts) != 3 or parts[0] != "lib" or parts[2] not in ("libcocos2dcpp.so", "libcocos2d.so"):
                continue
            if entry.file_size > 256 * 1024 * 1024:
                raise ValueError("Engine library exceeds 256 MiB inspection limit")
            with tempfile.TemporaryDirectory() as directory:
                path = pathlib.Path(directory) / "engine.so"
                with archive.open(entry) as source, path.open("wb") as target:
                    shutil.copyfileobj(source, target)
                output = subprocess.run(["readelf", "--wide", "--dyn-syms", str(path)],
                    check=True, capture_output=True, text=True, timeout=60).stdout
                defined = set()
                for line in output.splitlines():
                    fields = line.split()
                    if (len(fields) >= 8 and fields[0].endswith(":")
                            and fields[3] in ("FUNC", "IFUNC") and fields[4] in ("GLOBAL", "WEAK")
                            and fields[5] in ("DEFAULT", "PROTECTED") and fields[6] != "UND"):
                        defined.add(fields[7].split("@")[0])
                with path.open("rb") as stream:
                    digest = hashlib.sha256()
                    for chunk in iter(lambda: stream.read(65536), b""):
                        digest.update(chunk)
                report.append({"abi": parts[1], "library": parts[2], "sha256": digest.hexdigest(),
                    "exports": {key: value in defined for key, value in symbols.items()}})
    return {"apk": str(apk), "libraries": report, "note": "Export presence only; runtime ABI not verified."}

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", nargs="+")
    args = parser.parse_args()
    print(json.dumps([inspect(path) for path in args.apk], indent=2))
