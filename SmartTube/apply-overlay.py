#!/usr/bin/env python3
"""Reproducible overlay of reviewed, updated files from the user's SmartTube source backup."""
import sys, shutil, subprocess
from pathlib import Path
target=Path(sys.argv[1]).resolve()
head=subprocess.check_output(["git","-C",str(target),"rev-parse","HEAD"],text=True).strip()
if head!="a4e27f4b4b3883a6a0ecb91528cf3b899584708a":
 raise RuntimeError(f"Unexpected base revision: {head}")
overlay=Path(__file__).parent/"overlay"
for src in overlay.rglob("*"):
 if src.is_file():
  dst=target/src.relative_to(overlay);dst.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(src,dst);print(src.relative_to(overlay))
