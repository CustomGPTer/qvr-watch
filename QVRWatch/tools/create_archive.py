#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
"""Package all source, private recovery/signing files, release APKs and offline tools."""
from pathlib import Path
import argparse,hashlib,zipfile
root=Path(__file__).resolve().parents[1]
parser=argparse.ArgumentParser();parser.add_argument('--output',type=Path,default=root.parent/'deliverables/QVR_Watch_PRIVATE_Full_Recovery_1_0_0_With_Toolchain.zip');args=parser.parse_args()
files=[p for p in sorted(root.rglob('*')) if p.is_file() and 'build' not in p.relative_to(root).parts and '__pycache__' not in p.parts and p.suffix not in ('.pyc','.idsig') and p.name!='CHECKSUMS_SHA256.txt']
(root/'CHECKSUMS_SHA256.txt').write_text(''.join(hashlib.sha256(p.read_bytes()).hexdigest()+'  '+p.relative_to(root).as_posix()+'\n' for p in files))
files.append(root/'CHECKSUMS_SHA256.txt');args.output.parent.mkdir(parents=True,exist_ok=True)
with zipfile.ZipFile(args.output,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=6) as z:
 for p in files:z.write(p,p.relative_to(root.parent))
print('Archive:',args.output,'files:',len(files),'bytes:',args.output.stat().st_size)
