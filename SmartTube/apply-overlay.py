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


# Fire TV requires an active MediaSession even if playback notifications were disabled.
# Patch only the exact pinned upstream statement; do not create a competing session.
fragment=target/"smarttubetv/src/main/java/com/liskovsoft/smartyoutubetv2/tv/ui/playback/PlaybackFragment.java"
code=fragment.read_text()
old="mMediaSession.setActive(!disableNotifications);"
new="""boolean fireTv = "Amazon".equalsIgnoreCase(android.os.Build.MANUFACTURER)
                || getContext().getPackageManager().hasSystemFeature("amazon.hardware.fire_tv");
        mMediaSession.setActive(fireTv || !disableNotifications);"""
if code.count(old)!=1:
 raise RuntimeError("SmartTube playback session changed; review the Fire TV voice integration")
fragment.write_text(code.replace(old,new))
print("Fire TV voice session: active during playback")


# Review anchors against the exact pinned upstream tree before applying.
import runpy
runpy.run_path(str(Path(__file__).parent/"firetv-voice.py"))["patch_voice"](target)
