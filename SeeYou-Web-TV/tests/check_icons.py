"""Verify launcher resources are opaque RGB and have density-specific dimensions."""
from pathlib import Path
import struct
from xml.etree import ElementTree as ET
root=Path(__file__).resolve().parent.parent/'app/src/main'
count=0
for density,n in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
 for name in ['ic_seeyou','ic_seeyou_live','ic_seeyou_site']:
  b=(root/f'res/mipmap-{density}/{name}.png').read_bytes();assert b[:8]==b'\x89PNG\r\n\x1a\n';w,h,depth,col=struct.unpack('>IIBB',b[16:26]);assert (w,h,depth,col)==(n,n,8,2),name;assert b'tRNS' not in b;count+=1
for density,w,h in [('mdpi',160,90),('hdpi',240,135),('xhdpi',320,180),('xxhdpi',480,270),('xxxhdpi',640,360)]:
 for name in ['seeyou_banner','seeyou_live_banner','seeyou_site_banner']:
  b=(root/f'res/drawable-{density}/{name}.png').read_bytes();assert struct.unpack('>IIBB',b[16:26])==(w,h,8,2),name;assert b'tRNS' not in b;count+=1
ns='{http://schemas.android.com/apk/res/android}'
m=ET.parse(root/'AndroidManifest.xml').getroot();app=m.find('application');activity=app.find('activity')
for node in [app,activity]:
 assert node.get(ns+'icon')=='${appIcon}' and node.get(ns+'banner')=='${appBanner}'
print('PASS',count,'opaque launcher images and manifest references')
