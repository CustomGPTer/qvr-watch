#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# QVR Watch – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
"""Build optional native Android instrumentation APKs. Requires tools/build.py first."""
from build import *
permissions()
for module,package in [('watch','uk.co.qvr.watch'),('control','uk.co.qvr.watchcontrol')]:
    out=ROOT/'build'/('validation-'+module);out.mkdir(parents=True,exist_ok=True);(out/'classes').mkdir(exist_ok=True)
    manifest=out/'AndroidManifest.xml'
    manifest.write_text(f'''<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="uk.co.qvr.validation.{module}"><uses-sdk android:minSdkVersion="29" android:targetSdkVersion="37"/><instrumentation android:name="uk.co.qvr.validation.Smoke" android:targetPackage="{package}" android:label="QVR runtime smoke tests"/><application android:label="QVR validation" android:allowBackup="false" android:hasCode="true"/></manifest>''')
    run(BT/'aapt2','link','-o',out/'base.apk','--manifest',manifest,'-I',PLATFORM)
    run(JAVA,'-jar',TC/'ecj-3.42.0.jar','-1.8','-encoding','UTF-8','-nowarn','-classpath',str(PLATFORM)+os.pathsep+str(ROOT/'build'/module/'classes'),'-d',out/'classes',ROOT/'project/validation/src/uk/co/qvr/validation/Smoke.java')
    with zipfile.ZipFile(out/'classes.jar','w') as z:
        for p in (out/'classes').rglob('*.class'):z.write(p,p.relative_to(out/'classes'))
    run(JAVA,'-cp',BT/'lib/d8.jar','com.android.tools.r8.D8','--min-api','29','--lib',PLATFORM,'--classpath',ROOT/'build'/module/'classes.jar','--output',out,out/'classes.jar')
    shutil.copyfile(out/'base.apk',out/'unsigned.apk')
    with zipfile.ZipFile(out/'unsigned.apk','a',compression=zipfile.ZIP_DEFLATED) as z:z.write(out/'classes.dex','classes.dex')
    run(BT/'zipalign','-f','-P','16','4',out/'unsigned.apk',out/'aligned.apk')
    final=ROOT/'verification'/('QVR_'+module+'_Validation.apk')
    run(JAVA,'-jar',BT/'lib/apksigner.jar','sign','--ks',ROOT/'signing/QVR_Modern_Signing_Key.p12','--ks-key-alias','qvr-modern','--ks-pass','file:'+str(ROOT/'signing/signing-password.txt'),'--out',final,out/'aligned.apk')
    run(JAVA,'-jar',BT/'lib/apksigner.jar','verify','--min-sdk-version','29',final)
    print('Built validation APK:',final)
