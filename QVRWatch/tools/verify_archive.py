#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
from pathlib import Path
import hashlib,sys
root=Path(__file__).resolve().parents[1]
checks=root/'CHECKSUMS_SHA256.txt'
count=0
for line in checks.read_text().splitlines():
    expected,relative=line.split('  ',1)
    file=root/relative
    if not file.is_file():raise SystemExit('MISSING: '+relative)
    if hashlib.sha256(file.read_bytes()).hexdigest()!=expected:raise SystemExit('CHANGED: '+relative)
    count+=1
print('PASS:',count,'recovery-file SHA-256 checksums')
