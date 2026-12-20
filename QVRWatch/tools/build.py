#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
"""Offline Linux x86_64 build for the two Android apps; Python 3 is the only host dependency."""
from pathlib import Path
import hashlib, os, shutil, subprocess, sys, zipfile
ROOT=Path(__file__).resolve().parents[1]
TC=ROOT/'toolchain'; BT=TC/'sdk/build-tools/37.0.0'; JAVA=TC/'jdk/bin/java'
PLATFORM=TC/'sdk/platforms/android-37.2/android.jar'
ENV=os.environ.copy(); ENV['JAVA_HOME']=str(TC/'jdk'); ENV['PATH']=str(TC/'jdk/bin')+os.pathsep+ENV.get('PATH','')

def run(*args, **kwargs):
    subprocess.run([str(a) for a in args],check=True,env=ENV,**kwargs)

def permissions():
    for folder in (TC/'jdk/bin',TC/'jdk/lib',BT):
        for p in folder.iterdir():
            if p.is_file() and (p.suffix=='' or p.name=='libjexec.so'):p.chmod(p.stat().st_mode|0o111)

def build(module,package,label,filename):
    src=ROOT/'project'/module; out=ROOT/'build'/module
    if out.exists():shutil.rmtree(out)
    out.mkdir(parents=True);(out/'classes').mkdir();(out/'generated').mkdir()
    run(BT/'aapt2','compile','--dir',src/'res','-o',out/'res.zip')
    run(BT/'aapt2','link','-o',out/'resources.apk','--manifest',src/'AndroidManifest.xml','-I',PLATFORM,'--java',out/'generated','--min-sdk-version','29','--target-sdk-version','37','--version-code','2','--version-name','1.0.1-beta1',out/'res.zip')
    sources=sorted((src/'src').rglob('*.java'))+sorted((ROOT/'project/common/src').rglob('*.java'))+sorted((out/'generated').rglob('*.java'))
    run(JAVA,'-jar',TC/'ecj-3.42.0.jar','-1.8','-encoding','UTF-8','-nowarn','-classpath',PLATFORM,'-d',out/'classes',*sources)
    with zipfile.ZipFile(out/'classes.jar','w') as archive:
        for p in sorted((out/'classes').rglob('*.class')):archive.write(p,p.relative_to(out/'classes'))
    run(JAVA,'-cp',BT/'lib/d8.jar','com.android.tools.r8.D8','--release','--min-api','29','--lib',PLATFORM,'--output',out,out/'classes.jar')
    shutil.copyfile(out/'resources.apk',out/'unsigned.apk')
    with zipfile.ZipFile(out/'unsigned.apk','a',compression=zipfile.ZIP_DEFLATED) as archive:archive.write(out/'classes.dex','classes.dex')
    run(BT/'zipalign','-f','-P','16','4',out/'unsigned.apk',out/'aligned.apk')
    final=ROOT/'release'/filename;final.parent.mkdir(exist_ok=True)
    run(JAVA,'-jar',BT/'lib/apksigner.jar','sign','--ks',ROOT/'signing/QVR_Modern_Signing_Key.p12','--ks-key-alias','qvr-modern','--ks-pass','file:'+str(ROOT/'signing/signing-password.txt'),'--v1-signing-enabled','true','--v2-signing-enabled','true','--v3-signing-enabled','true','--out',final,out/'aligned.apk')
    run(JAVA,'-jar',BT/'lib/apksigner.jar','verify','--verbose','--print-certs','--min-sdk-version','29',final)
    run(BT/'zipalign','-c','-P','16','4',final)
    run(BT/'aapt2','dump','badging',final)
    print('BUILT',label,package,hashlib.sha256(final.read_bytes()).hexdigest(),flush=True)

if __name__=='__main__':
    permissions()
    build('watch','uk.co.qvr.watch','QVR Watch','QVR_Watch_1_0_1_beta1.apk')
    build('control','uk.co.qvr.watchcontrol','QVR Watch Control','QVR_Watch_Control_1_0_1_beta1.apk')
