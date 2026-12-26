#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
from pathlib import Path
import hashlib,json,os,subprocess,sys,zipfile,xml.etree.ElementTree as ET
from build import ROOT,BT,JAVA,JAVAC,ENV,prerequisites,run,VERSION,CODE
import argparse
parser=argparse.ArgumentParser()
parser.add_argument('--signed',type=Path,nargs=2,metavar=('WATCH','CONTROL'),help='verify signed release paths instead of aligned builds')
args=parser.parse_args()
prerequisites(bool(args.signed))
out=ROOT/'build/tests';out.mkdir(parents=True,exist_ok=True)
run(*JAVAC,'-source','8','-target','8','-encoding','UTF-8','-nowarn','-d',out,ROOT/'project/common/src/uk/co/qvr/link/Policy.java',ROOT/'project/common/src/uk/co/qvr/link/Wire.java',ROOT/'project/tests/HostTests.java')
run(JAVA,'-cp',out,'HostTests')
expected='15916b430e10bc5d67b5926e7d8004a469d88e7a31fc3a4d1572b0547edf4be3'
checks=0;results=[]
def check(value,msg):
 global checks
 checks+=1
 if not value:raise AssertionError(msg)
ns='{http://schemas.android.com/apk/res/android}'
for index,(module,package) in enumerate([('watch','uk.co.qvr.watch'),('control','uk.co.qvr.watchcontrol')]):
 apk=args.signed[index] if args.signed else ROOT/'build'/module/'aligned.apk'
 if not apk.is_file(): raise SystemExit('Missing '+str(apk)+'. Build both apps with python3 tools/build.py first.')
 if args.signed:
  cert=subprocess.check_output([str(JAVA),'-jar',str(BT/'lib/apksigner.jar'),'verify','--verbose','--print-certs','--min-sdk-version','24',str(apk)],env=ENV,text=True)
  check('certificate SHA-256 digest: '+expected in cert,'Signing identity mismatch')
  check('Verified using v2 scheme (APK Signature Scheme v2): true' in cert,'Missing v2 signing')
  check('Verified using v3 scheme (APK Signature Scheme v3): true' in cert,'Missing v3 signing')
 run(BT/'zipalign','-c','-P','16','4',apk)
 badging=subprocess.check_output([str(BT/'aapt2'),'dump','badging',str(apk)],env=ENV,text=True)
 check("package: name='"+package+"'" in badging,'Wrong compiled package')
 check("minSdkVersion:'29'" in badging,'Wrong minimum Android version')
 check("targetSdkVersion:'37'" in badging,'Wrong target')
 check(f"versionCode='{CODE}'" in badging,'Version code mismatch')
 check(f"versionName='{VERSION}'" in badging,'Version name mismatch')
 check('android.permission.BLUETOOTH_ADMIN' not in badging,'Unneeded Bluetooth administration access')
 check('android.permission.INTERNET' not in badging,'Unexpected internet permission')
 check('android.permission.READ_MEDIA_VIDEO' not in badging,'Unneeded library access')
 with zipfile.ZipFile(apk) as z:
  check(z.testzip() is None,'Damaged APK entry')
  if args.signed:
   with zipfile.ZipFile(ROOT/'build'/module/'aligned.apk') as unsigned:
    check({n:z.read(n) for n in z.namelist() if not n.startswith('META-INF/')}=={n:unsigned.read(n) for n in unsigned.namelist()},'Signed payload differs from build')
  check('classes.dex' in z.namelist(),'Missing app code');check('AndroidManifest.xml' in z.namelist(),'Missing compiled manifest')
  check(not any('signing-password' in n or n.endswith(('.p12','.jks')) for n in z.namelist()),'Secrets included in APK')
 tree=ET.parse(ROOT/'project'/module/'AndroidManifest.xml').getroot();app=tree.find('application')
 check(app.attrib[ns+'allowBackup']=='false','Pairing identity must not be restored to a different device')
 for service in app.findall('service'):check(service.attrib[ns+'exported']=='false','Externally accessible control service')
 perms={p.attrib[ns+'name'] for p in tree.findall('uses-permission')}
 if module=='watch':
  check('android.permission.CAMERA' in perms,'Missing camera permission')
  check('android.permission.FOREGROUND_SERVICE_MICROPHONE' in perms,'Missing microphone service permission')
 else:check('android.permission.CAMERA' not in perms,'Controller should not request its phone camera')
 results.append({'file':apk.name,'package':package,'version':VERSION,'versionCode':int(CODE),'minSdk':29,'targetSdk':37,'certificateSha256':expected if args.signed else None,'sha256':hashlib.sha256(apk.read_bytes()).hexdigest(),'bytes':apk.stat().st_size})
(out/'apk_manifest.json').write_text(json.dumps(results,indent=2)+'\n')
print('PASS:',checks, 'signed APK checks including identity, payload and alignment' if args.signed else 'unsigned APK, manifest and alignment checks')
print('NOT RUN: watch camera capture, physical Bluetooth pairing/control, screen-off operation and device UI. No Android device/emulator connected.')
