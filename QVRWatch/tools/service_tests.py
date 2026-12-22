#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
"""Exercise compiled production services against deterministic Android test doubles."""
from build import ROOT,JAVA,JAVAC,PLATFORM,run,prerequisites
from pathlib import Path
import os,sys,shutil
prerequisites()
if len(sys.argv)!=2 or not Path(sys.argv[1]).is_file():
    raise SystemExit("Supply the path to org.json:json:20240303 as the only argument.")
out=ROOT/'build/service-tests'
if out.exists(): shutil.rmtree(out)
out.mkdir(parents=True)
test=ROOT/'project/tests'
cp=os.pathsep.join(map(str,[out,ROOT/'build/watch/classes',ROOT/'build/control/classes',Path(sys.argv[1]),PLATFORM]))
run(*JAVAC,'-source','8','-target','8','-nowarn','-encoding','UTF-8','-cp',cp,'-d',out,
    *sorted((test/'doubles').glob('*.java')),test/'ServiceTests.java')
run(JAVA,'-cp',cp,'uk.co.qvr.watch.ServiceTests')
