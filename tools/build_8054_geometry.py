#!/usr/bin/env python3
"""Build Projection Correction from pinned 8054 STOCK. Files only; never ADB.

Preserves all hardware/key/reset methods. Adds one presentation callback at
each checkDisplay return, saving the Activity before OEM code reuses p0.
"""
import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET
import zipfile

STOCK='cb7482bae7427d7ec0abef6a54cdc4c2757de09a5abf3d7b407783bb1da90522'
METHOD=re.compile(r'^\.method ([^\n]+)\n.*?^\.end method',re.M|re.S)
A='{http://schemas.android.com/apk/res/android}'
ROOT=Path(__file__).resolve().parents[1]


def run(args):
    result=subprocess.run([str(x) for x in args],capture_output=True,text=True,encoding='utf-8',errors='replace')
    if result.returncode:
        raise RuntimeError('Tool failed: '+str(args[0])+'\n'+result.stdout[-3000:]+result.stderr[-3000:])
    return result.stdout


def normalized(text):
    return '\n'.join(l for l in text.splitlines() if not re.match(r'^\s*(#|\.line\b|\.source\b|\.local\b|\.end local|\.restart local|\.prologue|\.epilogue)',l))


def methods(folder):
    return {(p.relative_to(folder).as_posix(),m[1]):normalized(m[0]) for p in folder.rglob('*.smali')
            for m in METHOD.finditer(p.read_text(encoding='utf-8'))}


def public(folder):
    return {(n.get('type'),n.get('name')):n.get('id') for n in ET.parse(folder/'res/values/public.xml').getroot()}


def patch_presentation(folder):
    changed=[]
    for name in ('FourCornerActivity','HVKeystoneActivity','DigitalZoomActivity'):
        p=folder/'smali/com/rjpj/tcorrection'/(name+'.smali')
        text=p.read_text(encoding='utf-8')
        match=next(m for m in METHOD.finditer(text) if m[1]=='private checkDisplay()V')
        method=match[0]; local=re.search(r'\.locals (\d+)',method); count=int(local[1])
        assert count<15 and all(int(v)<count for v in re.findall(r'\bv(\d+)\b',method))
        method=method.replace(local[0],'.locals '+str(count+1)+'\n\n    move-object v'+str(count)+', p0',1)
        assert 'return-void' in method
        method=method.replace('    return-void','    invoke-static {v'+str(count)+'}, Ldev/projectorsoft/geometry/GeometryOverlay;->refresh(Landroid/app/Activity;)V\n\n    return-void')
        p.write_text(text[:match.start()]+method+text[match.end():],encoding='utf-8')
        changed.append(p.relative_to(folder).as_posix())
    return changed


def vector(path,paths,width=576,height=324):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="'+str(width)+'dp" android:height="'+str(height)+'dp" android:viewportWidth="'+str(width)+'" android:viewportHeight="'+str(height)+'">\n'+paths+'\n</vector>\n',encoding='utf-8')


def replace_resources(folder):
    # Remove only named image copies inside this NEW decoded workspace.
    for category,name in [('drawable','keystone'),('drawable','keystone_bg'),('mipmap','ic_launcher')]:
        for directory in (folder/'res').glob(category+'*'):
            for path in directory.glob(name+'.*'):
                assert path.resolve().is_relative_to(folder.resolve()) and path.is_file()
                path.unlink()
    lines=' '.join('M%d,0 L%d,324'%(x,x) for x in range(0,577,36))+' '+' '.join('M0,%d L576,%d'%(y,y) for y in range(0,325,36))
    grid='<path android:fillColor="#FFF8F9FA" android:pathData="M0,0 H576 V324 H0 Z"/>\n'
    grid+='<path android:strokeColor="#FF45484D" android:strokeWidth="0.7" android:fillColor="#00000000" android:pathData="'+lines+'"/>\n'
    grid+='<path android:strokeColor="#FF202124" android:strokeWidth="1.5" android:fillColor="#00000000" android:pathData="M288,126 A36,36 0,1 0,288,198 A36,36 0,1 0,288,126 M238,162 H338 M288,112 V212"/>'
    vector(folder/'res/drawable/keystone.xml',grid)
    (folder/'res/drawable/keystone_bg.xml').write_text('<shape xmlns:android="http://schemas.android.com/apk/res/android"><solid android:color="#FF292C32"/></shape>\n',encoding='utf-8')
    vector(folder/'res/mipmap/ic_launcher.xml',
        '<path android:fillColor="#FF30343B" android:pathData="M4,4 H92 V92 H4 Z"/>\n'
        '<path android:strokeColor="#FFE8EAED" android:strokeWidth="3" android:fillColor="#00000000" android:pathData="M22,30 L74,22 L78,73 L18,78 Z M26,48 H72 M48,28 V74"/>\n'
        '<path android:strokeColor="#FF8AB4F8" android:strokeWidth="5" android:fillColor="#00000000" android:pathData="M14,34 V22 H28 M68,14 H82 V28 M14,66 V84 H28 M68,80 H84 V64"/>',96,96)
    for path in (folder/'res').glob('values*/strings.xml'):
        tree=ET.parse(path); changes=False
        for node in tree.getroot():
            if node.get('name')=='app_name':node.text='Projection Correction';changes=True
            if path.parent.name=='values-ru' and node.get('name') in ('reset','rjpublic_bottom_tips_split_reset'):
                node.text='Сброс коррекции';changes=True
        if changes:tree.write(path,encoding='utf-8',xml_declaration=True)


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('stock',type=Path);p.add_argument('work',type=Path);p.add_argument('output',type=Path)
    p.add_argument('--apktool',required=True,type=Path);p.add_argument('--android-jar',required=True,type=Path)
    p.add_argument('--build-tools',required=True,type=Path);p.add_argument('--key-dir',required=True,type=Path)
    p.add_argument('--java',default='java');p.add_argument('--javac',default='javac')
    args=p.parse_args()
    assert hashlib.sha256(args.stock.read_bytes()).hexdigest()==STOCK,'Wrong firmware base'
    assert not args.work.exists(),'Use a new empty workspace; never overwrite a decoded tree'
    args.work.mkdir(parents=True);args.output.mkdir(parents=True,exist_ok=True)
    decoded=args.work/'decoded';framework=args.work/'framework'
    run([args.java,'-jar',args.apktool,'d',args.stock,'-o',decoded,'-p',framework])
    before=methods(decoded);before_ids=public(decoded)
    changed=patch_presentation(decoded);replace_resources(decoded)
    info=decoded/'apktool.yml';text=info.read_text(encoding='utf-8')
    text,count=re.subn(r"(?m)^([ \t]*)versionCode: ['\"]?33['\"]?[ \t]*$",r"\1versionCode: '34'",text)
    assert count==1,'Unexpected stock versionCode'
    text,count=re.subn(r"(?m)^([ \t]*)versionName: ['\"]?13['\"]?[ \t]*$",r"\1versionName: '14'",text)
    assert count==1,'Unexpected stock versionName'
    info.write_text(text,encoding='utf-8')
    after=methods(decoded)
    delta=[key for key in before if before[key]!=after.get(key)]
    assert len(delta)==3 and all(key[1]=='private checkDisplay()V' for key in delta)
    assert before.keys()==after.keys() and before_ids==public(decoded)
    classes=args.work/'classes';dex=args.work/'dex';classes.mkdir();dex.mkdir()
    sources=list((ROOT/'app/geometry8054-mod/src/main/java').rglob('*.java'))
    run([args.javac,'-source','8','-target','8','-cp',args.android_jar,'-d',classes,*sources])
    run([args.java,'-cp',args.build_tools/'lib/d8.jar','com.android.tools.r8.D8','--min-api','33','--lib',args.android_jar,'--output',dex,*classes.rglob('*.class')])
    rebuilt=args.work/'rebuilt.apk'
    run([args.java,'-jar',args.apktool,'b',decoded,'-o',rebuilt,'-p',framework])
    unsigned=args.work/'unsigned.apk'
    with zipfile.ZipFile(rebuilt) as src,zipfile.ZipFile(unsigned,'w') as dest:
        for entry in src.infolist():
            if not entry.filename.startswith('META-INF/'):dest.writestr(entry,src.read(entry))
        dest.writestr('classes2.dex',(dex/'classes.dex').read_bytes())
    def exe(name):return args.build_tools/(name+('.exe' if sys.platform=='win32' else ''))
    aligned=args.work/'aligned.apk';run([exe('zipalign'),'-f','-p','4',unsigned,aligned])
    output=args.output/'ProjectionCorrection-8054-v34.apk'
    signer=[args.java,'-jar',args.build_tools/'lib/apksigner.jar']
    run([*signer,'sign','--key',args.key_dir/'platform.pk8','--cert',args.key_dir/'platform.x509.pem','--out',output,aligned])
    cert=run([*signer,'verify','--verbose','--print-certs',output])
    assert 'c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8' in cert
    final=args.work/'verified';run([args.java,'-jar',args.apktool,'d',output,'-o',final,'-p',framework])
    result=methods(final);original={k:v for k,v in result.items() if not k[0].startswith('smali_classes2/')}
    assert set(original)==set(before)
    roundtrip=[k for k in before if before[k]!=original[k]]
    assert len(roundtrip)==3 and all(k[1]=='private checkDisplay()V' for k in roundtrip)
    assert public(final)==before_ids
    labels=[n.text for p in (final/'res').glob('values*/strings.xml')
            for n in ET.parse(p).getroot() if n.get('name')=='app_name']
    assert labels and set(labels)=={'Projection Correction'},'Unexpected localized application label'
    original_manifest=ET.parse(decoded/'AndroidManifest.xml').getroot()
    final_manifest=ET.parse(final/'AndroidManifest.xml').getroot()
    for tree in (original_manifest,final_manifest):
        for key in list(tree.attrib):
            if key in (A+'compileSdkVersion',A+'compileSdkVersionCodename','platformBuildVersionCode','platformBuildVersionName'):
                tree.attrib.pop(key)
    assert ET.tostring(original_manifest)==ET.tostring(final_manifest),'Unexpected manifest component change'
    report={'source_sha256':STOCK,'apk_sha256':hashlib.sha256(output.read_bytes()).hexdigest(),
        'versionCode':34,'label':'Projection Correction','status':'BUILT_UNTESTED',
        'changed_original_methods':[list(k) for k in roundtrip],
        'original_resource_ids_preserved':len(before_ids),'new_dex':'classes2.dex','device_access':False}
    (args.output/'verification.json').write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
    (args.output/'SHA256SUMS').write_text(report['apk_sha256']+'  '+output.name+'\n',encoding='utf-8')
    print(json.dumps(report,indent=2))


if __name__=='__main__':
    main()
