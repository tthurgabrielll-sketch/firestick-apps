"""Convert the pinned StevenBlack base hosts file into a compact APK asset."""
from pathlib import Path
import sys,re
source=Path(sys.argv[1])
assets=Path(sys.argv[2]);assets.mkdir(parents=True,exist_ok=True)
domain=re.compile(r"(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")
hosts=set()
for line in (source/"hosts").read_text(encoding="utf-8",errors="strict").splitlines():
    fields=line.split("#",1)[0].split()
    if len(fields)<2 or fields[0] not in ("0.0.0.0","127.0.0.1"):continue
    for name in fields[1:]:
        h=name.lower().rstrip(".")
        if domain.fullmatch(h) and not h.endswith((".localhost",".local")) and not h.replace(".","").isdigit():
            hosts.add(h)
if not 10000<=len(hosts)<=250000:raise ValueError(f"Unexpected hosts count: {len(hosts)}")
(assets/"privacy-hosts.txt").write_text("\n".join(sorted(hosts))+"\n",encoding="ascii")
(assets/"privacy-hosts-LICENSE.txt").write_text((source/"license.txt").read_text()+"\nSource: https://github.com/StevenBlack/hosts/tree/0097ddebeced34b7fbd7bebf014116606ad800b8\nThe unified base list aggregates contributed lists; see the source hosts header and data directories for original source notices.\n"+ "\n".join([l for l in (source/"hosts").read_text().splitlines() if l.startswith("#")][:400])+"\n")
print(f"Bundled {len(hosts)} privacy/adware domains")
