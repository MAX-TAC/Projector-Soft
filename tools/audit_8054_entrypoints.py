"""Compare complete binary Manifest contracts and extract code-based navigation evidence.

No device access. Usage: STOCK_APK MOD_APK DECODED OUTPUT_JSON [EXTERNAL_DECODED ...]
Class references, Intent invocations and string-only leads are reported separately.
"""
import hashlib
import json
import re
import sys
import zipfile
from collections import defaultdict
from pathlib import Path
from patch_axml_compat_aliases import StringPool, chunkinfo, STRINGS, START, END, u16, u32

REQUIRED = ['SETTINGS','WIFI_SETTINGS','BLUETOOTH_SETTINGS','DISPLAY_SETTINGS','SOUND_SETTINGS',
            'APPLICATION_SETTINGS','APPLICATION_DETAILS_SETTINGS','DEVICE_INFO_SETTINGS','DATE_SETTINGS',
            'LOCALE_SETTINGS','INPUT_METHOD_SETTINGS','ACCESSIBILITY_SETTINGS','INTERNAL_STORAGE_SETTINGS']


def manifest(apk):
    with zipfile.ZipFile(apk) as archive: raw=archive.read('AndroidManifest.xml')
    offset=u16(raw,2); stack=[]; root=None
    while offset<len(raw):
        kind,_,size=chunkinfo(raw,offset); c=raw[offset:offset+size]
        if kind==STRINGS: pool=StringPool(c)
        elif kind==START:
            attrs={}
            for i in range(u16(c,28)):
                pos=16+u16(c,24)+20*i; value=u32(c,pos+16); typ=c[pos+15]
                attrs[pool.values[u32(c,pos+4)]]=pool.values[value] if typ==3 else bool(value) if typ==0x12 else value
            node={'tag':pool.values[u32(c,20)],'attrs':attrs,'children':[]}
            if stack: stack[-1]['children'].append(node)
            else: root=node
            stack.append(node)
        elif kind==END: stack.pop()
        offset+=size
    assert root and not stack
    app=next(n for n in root['children'] if n['tag']=='application')
    components={n['attrs']['name']:n for n in app['children'] if n['tag'] in ('activity','activity-alias','service','receiver','provider')}
    return {'sha256':hashlib.sha256(raw).hexdigest(),'attrs':root['attrs'],'application':app['attrs'],
            'permissions':[n for n in root['children'] if 'permission' in n['tag']], 'components':components}


def actions(view):
    result=defaultdict(list)
    for name,node in view['components'].items():
        if node['tag'] not in ('activity','activity-alias'): continue
        for f in node['children']:
            if f['tag']!='intent-filter':continue
            categories=[n['attrs'].get('name') for n in f['children'] if n['tag']=='category']
            for n in f['children']:
                if n['tag']=='action':
                    result[n['attrs']['name']].append({'component':name,'target':node['attrs'].get('targetActivity',name),
                        'exported':node['attrs'].get('exported',bool(node['children'])),'categories':categories,
                        'filter_attrs':f['attrs'],'data':[n['attrs'] for n in f['children'] if n['tag']=='data']})
    return dict(result)


def code_evidence(roots, activity_names):
    evidence=[]; extras=[]; remote=[]
    names={n.replace('.','/') for n in activity_names}
    for root in roots:
        for path in root.glob('smali*/**/*.smali'):
            if path.name.startswith('R$') or path.name=='R.smali':continue
            text=path.read_text(encoding='utf-8'); owner=re.search(r'^\.class[^\n]* L([^;]+);',text,re.M)
            owner=owner[1] if owner else path.name
            for match in re.finditer(r'^\.method[^\n]*\n.*?^\.end method',text,re.M|re.S):
                body=match[0]; signature=body.splitlines()[0]; strings=re.findall(r'const-string(?:/jumbo)? \w+, "([^"\n]*)"',body)
                refs=sorted({n for n in re.findall(r'(?:const-class \w+, |new-instance \w+, )L([^;]+);',body) if n in names})
                calls=[l.strip() for l in body.splitlines() if l.strip().startswith('invoke-') and any(t in l for t in (
                    'Intent;->','Context;->startActivity','Activity;->startActivity','Context;->startService','Activity;->startService','SettingsFragmentProvider;->'))]
                intent_actions=sorted({s for s in strings if s.startswith(('android.settings.','com.android.settings.','com.android.tv.settings.'))})
                if refs or intent_actions:
                    evidence.append({'source_root':str(root),'file':str(path.relative_to(root)),'owner':owner,'method':signature,
                        'class_references':refs,'intent_invocations':calls,'action_strings':intent_actions,
                        'classification':'CODE_REFERENCE_WITH_INTENT_CALL' if calls and refs else 'CLASS_REFERENCE' if refs else 'STRING_LEAD_NOT_A_CALL'})
                if owner in names and ('Extra(' in body or 'getExtras()' in body or 'Landroid/os/Bundle;->get' in body):
                    extras.append({'owner':owner,'method':signature,'strings':strings,
                        'calls':[l.strip() for l in body.splitlines() if l.strip().startswith('invoke-') and ('Extra' in l or 'getExtras' in l or 'Bundle;->get' in l)]})
                if ('FloatMenuService' in owner or 'FloatMenuManager' in owner or 'onKey' in signature) and any(t in body for t in ('0x133','menu_index','focus_id','secondary_controller_class','KEYCODE_SETTINGS')):
                    remote.append({'owner':owner,'file':str(path.relative_to(root)),'method':signature,'strings':strings,
                        'invocations':[l.strip() for l in body.splitlines() if l.strip().startswith('invoke-')]})
    return evidence,extras,remote


def audit(stock_apk,mod_apk,decoded,external=()):
    stock=manifest(stock_apk);mod=manifest(mod_apk);before=actions(stock);after=actions(mod)
    changed={n:{'stock':stock['components'].get(n),'modified':mod['components'].get(n)}
             for n in sorted(stock['components'].keys()|mod['components'].keys()) if stock['components'].get(n)!=mod['components'].get(n)}
    activity_names=[n for n,v in stock['components'].items() if v['tag'] in ('activity','activity-alias')]
    refs,extras,remote=code_evidence([decoded,*external],activity_names)
    return {'stock':stock,'modified':mod,'component_delta':changed,
        'stock_actions':before,'modified_actions':after,
        'required_actions':{f'android.settings.{a}':{'stock':before.get(f'android.settings.{a}',[]),'modified':after.get(f'android.settings.{a}',[])} for a in REQUIRED},
        'code_references':refs,'intent_extras_reads':extras,'remote_key_evidence':remote,
        'limits':['PackageManager runtime enable/default-handler state is not measured.',
                  'String leads are not proof of an executed Intent.',
                  'External callers are limited to the supplied exact decompilations; unknown third-party APKs are not claimed covered.']}


if __name__=='__main__':
    stock,mod,decoded,out,*external=map(Path,sys.argv[1:]);result=audit(stock,mod,decoded,external)
    out.parent.mkdir(parents=True,exist_ok=True);out.write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    print(json.dumps({'stock_activities':sum(n['tag'] in ('activity','activity-alias') for n in result['stock']['components'].values()),
        'stock_actions':len(result['stock_actions']),'component_delta':len(result['component_delta']),
        'code_reference_records':len(result['code_references']),'extras_methods':len(result['intent_extras_reads'])}))
