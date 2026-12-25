#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
"""Build two unsigned, aligned APKs using an external JDK and Android SDK."""
from pathlib import Path
import hashlib, os, shutil, subprocess, sys, zipfile, re
ROOT=Path(__file__).resolve().parents[1]
ENV=os.environ.copy()
if ENV.get("JAVA_HOME"):
    ENV["PATH"]=str(Path(ENV["JAVA_HOME"])/"bin")+os.pathsep+ENV.get("PATH","")
JAVA=shutil.which("java",path=ENV["PATH"])
JAVAC=[JAVA,"-m","jdk.compiler/com.sun.tools.javac.Main"]
SDK=Path(ENV.get("ANDROID_HOME") or ENV.get("ANDROID_SDK_ROOT") or Path.home()/"Android/Sdk")
BT=Path(ENV.get("BUILD_TOOLS", SDK/"build-tools/35.0.0"))
PLATFORM=Path(ENV.get("ANDROID_JAR", SDK/"platforms/android-36/android.jar"))
VERSION="1.0.3-beta3"
CODE="4"

def prerequisites(signed=False):
    missing=[]
    for cmd in ("aapt2","zipalign"):
        if not os.access(BT/cmd,os.X_OK): missing.append("executable "+str(BT/cmd))
    for f in [PLATFORM,BT/"lib/d8.jar"] + ([BT/"lib/apksigner.jar"] if signed else []):
        if not f.is_file(): missing.append(str(f))
    if not JAVA or subprocess.run([*JAVAC,"-version"],capture_output=True,env=ENV).returncode: missing.append("JDK 17+ (set JAVA_HOME or PATH)")
    elif int(re.search(r"\d+",subprocess.check_output([*JAVAC,"-version"],env=ENV,text=True)).group()) < 17:
        missing.append("JDK 17+")
    if missing: raise SystemExit("Missing prerequisites. Set ANDROID_HOME or BUILD_TOOLS and ANDROID_JAR. See BUILD_AND_SIGN.md.\n  "+"\n  ".join(missing))

def run(*args, **kwargs):
    subprocess.run([str(a) for a in args],check=True,env=ENV,**kwargs)

def build(module):
    src=ROOT/'project'/module; out=ROOT/'build'/module
    if out.exists():shutil.rmtree(out)
    out.mkdir(parents=True);(out/'classes').mkdir();(out/'generated').mkdir()
    run(BT/'aapt2','compile','--dir',src/'res','-o',out/'res.zip')
    run(BT/'aapt2','compile','--dir',ROOT/'project/common/res','-o',out/'text.zip')
    run(BT/'aapt2','link','-o',out/'resources.apk','--manifest',src/'AndroidManifest.xml','-I',PLATFORM,'--java',out/'generated','--min-sdk-version','29','--target-sdk-version','37','--version-code',CODE,'--version-name',VERSION,'--extra-packages','uk.co.qvr.link',out/'res.zip',out/'text.zip')
    sources=sorted((src/'src').rglob('*.java'))+sorted((ROOT/'project/common/src').rglob('*.java'))+sorted((out/'generated').rglob('*.java'))
    run(*JAVAC,'-source','8','-target','8','-encoding','UTF-8','-nowarn','-classpath',PLATFORM,'-d',out/'classes',*sources)
    with zipfile.ZipFile(out/'classes.jar','w') as archive:
        for p in sorted((out/'classes').rglob('*.class')):archive.write(p,p.relative_to(out/'classes'))
    run(JAVA,'-cp',BT/'lib/d8.jar','com.android.tools.r8.D8','--release','--min-api','29','--lib',PLATFORM,'--output',out,out/'classes.jar')
    shutil.copyfile(out/'resources.apk',out/'unsigned.apk')
    with zipfile.ZipFile(out/'unsigned.apk','a',compression=zipfile.ZIP_DEFLATED) as archive:archive.write(out/'classes.dex','classes.dex')
    run(BT/'zipalign','-f','-P','16','4',out/'unsigned.apk',out/'aligned.apk')
    run(BT/'zipalign','-c','-P','16','4',out/'aligned.apk')
    print('Built',out/'aligned.apk',flush=True)

if __name__=='__main__':
    prerequisites()
    for module in ['watch','control']: build(module)
