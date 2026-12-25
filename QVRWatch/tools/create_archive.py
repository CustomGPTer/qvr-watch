#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
"""Collect only source, documentation and build scripts. Never include build or signing folders."""
from pathlib import Path
import argparse,hashlib,zipfile
root=Path(__file__).resolve().parents[1]
parser=argparse.ArgumentParser()
parser.add_argument('--output',type=Path,default=root.parent/'QVR_Watch_1.0.3-beta3_Source.zip')
args=parser.parse_args()
files=[root/n for n in ['LICENSE','NOTICE','AGENTS.md','README_START_HERE.md','BUILD_AND_SIGN.md','SECURITY.md','docs/DEVICE_TESTING.md','docs/PROVENANCE.json']]
files+=sorted(p for p in (root/'project').rglob('*') if p.suffix in ('.java','.xml'))
files+=sorted((root/'tools').glob('*.py'))
for p in files:
    if p.is_symlink() or root not in p.resolve().parents: raise SystemExit("Unexpected link: "+str(p))
checks=''.join(hashlib.sha256(p.read_bytes()).hexdigest()+'  '+p.relative_to(root).as_posix()+'\n' for p in files)
args.output.parent.mkdir(parents=True,exist_ok=True)
prefix='QVR_Watch_1.0.3-beta3/'
with zipfile.ZipFile(args.output,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=6) as z:
    for p in files:z.write(p,prefix+p.relative_to(root).as_posix())
    z.writestr(prefix+'CHECKSUMS_SHA256.txt',checks)
print('Archive:',args.output,'files:',len(files)+1,'bytes:',args.output.stat().st_size)
