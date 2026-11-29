#!/usr/bin/env python3
"""Prepare an opt-in frame probe for a local, authorized test copy of a GD APK.

Input is a directory already decoded with apktool. No game files are distributed.
This does not change a device, package identity, licensing or signature checks.
"""
import argparse
import pathlib
import re
import shutil
import struct
import sys

FRAME_CLASS = """ .class public final Lspace/muchogdps/bootstrap/FrameProbe;
.super Ljava/lang/Object;

.method static constructor <clinit>()V
    .locals 1
    const-string v0, "mucho_cocos"
    invoke-static {v0}, Ljava/lang/System;->loadLibrary(Ljava/lang/String;)V
    return-void
.end method

.method public static native tick()V
.end method

.method public static safeTick()V
    .locals 1
    :try_start
    invoke-static {}, Lspace/muchogdps/bootstrap/FrameProbe;->tick()V
    :try_end
    .catch Ljava/lang/LinkageError; {:try_start .. :try_end} :unavailable
    return-void
    :unavailable
    move-exception v0
    return-void
.end method
""".lstrip()
CALL = "    invoke-static {}, Lspace/muchogdps/bootstrap/FrameProbe;->safeTick()V\n"
MACHINES = {"x86": (1,3), "x86_64":(2,62), "armeabi-v7a":(1,40), "arm64-v8a":(2,183)}

def check_elf(path,abi):
    with path.open("rb") as file:
        hdr=file.read(20)
    if len(hdr)!=20 or hdr[:4]!=b"\x7fELF" or hdr[5]!=1:
        raise ValueError("Invalid little-endian ELF: "+str(path))
    if (hdr[4],struct.unpack_from("<H",hdr,18)[0])!=MACHINES[abi]:
        raise ValueError("Wrong ELF architecture: "+str(path))

def prepare(root,libs):
    candidates=list(root.glob("smali*/org/cocos2dx/lib/Cocos2dxRenderer.smali"))
    if len(candidates)!=1:
        raise ValueError("Expected exactly one legacy Cocos2dxRenderer; found "+str(len(candidates)))
    renderer=candidates[0]
    original=renderer.read_text(encoding="utf-8")
    if "Lspace/muchogdps/bootstrap/FrameProbe;" in original:
        raise ValueError("Frame probe is already present")
    methods=list(re.finditer(r"(?ms)^\.method [^\n]*\bonDrawFrame\([^\n]*\n.*?^\.end method[^\n]*",original))
    if len(methods)!=1:
        raise ValueError("Expected exactly one onDrawFrame method")
    m=methods[0]
    calls=list(re.finditer(r"(?m)^[ \t]*invoke-(?:static|virtual|direct)(?:/range)?[ \t]+\{[^\n]*\},[ \t]*Lorg/cocos2dx/lib/Cocos2dxRenderer;->nativeRender\(\)V[ \t]*\r?\n",m.group()))
    if len(calls)!=1:
        raise ValueError("Expected exactly one nativeRender call; no patch applied")
    engine_abis=[p.name for p in (root/"lib").iterdir() if p.is_dir() and any((p/n).exists() for n in ("libcocos2dcpp.so","libcocos2d.so"))]
    if not engine_abis:
        raise ValueError("No recognized Cocos2d engine ABI")
    copies=[]
    for abi in engine_abis:
        if abi not in MACHINES:
            raise ValueError("Unsupported ABI: "+abi)
        src=libs/abi/"libmucho_cocos.so"
        check_elf(src,abi)
        dst=root/"lib"/abi/"libmucho_cocos.so"
        if dst.exists():
            raise ValueError("SDK library already exists")
        copies.append((src,dst))
    smali_dir=renderer.parents[3]
    target=smali_dir/"space/muchogdps/bootstrap/FrameProbe.smali"
    if target.exists():
        raise ValueError("Probe class already exists")
    pos=m.start()+calls[0].end()
    changed=original[:pos]+CALL+original[pos:]
    # All validation completed before changing the decoded copy.
    target.parent.mkdir(parents=True,exist_ok=True)
    target.write_text(FRAME_CLASS,encoding="utf-8")
    renderer.write_text(changed,encoding="utf-8")
    for src,dst in copies:
        shutil.copyfile(src,dst)
    return engine_abis

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("decoded_copy",type=pathlib.Path)
    parser.add_argument("native_lib_directory",type=pathlib.Path)
    args=parser.parse_args()
    try:
        abis=prepare(args.decoded_copy,args.native_lib_directory)
    except (OSError,ValueError) as exc:
        print("NOT PREPARED:",exc,file=sys.stderr)
        return 1
    print("Frame probe prepared for "+", ".join(abis))
    print("Rebuild and sign a separate test copy with your own key. Do not overwrite your installed game or saves.")
    return 0
if __name__=="__main__":
    sys.exit(main())
