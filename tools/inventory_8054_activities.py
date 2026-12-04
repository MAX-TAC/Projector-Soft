"""Inventory every declared STOCK Activity/alias without equating disabled with disposable.

Usage: python tools/inventory_8054_activities.py DECODED OUTPUT_JSON [STOCK_APK]
Reads exact binary Manifest and class inheritance; does not execute any component.
"""
import hashlib
import json
import re
import sys
import zipfile
from collections import Counter
from pathlib import Path
from patch_axml_compat_aliases import StringPool, chunkinfo, STRINGS, START, u16, u32


def inventory(root, stock_apk=None):
    if stock_apk is None:
        raw = (root / 'AndroidManifest.xml').read_bytes()
    else:
        with zipfile.ZipFile(stock_apk) as archive: raw = archive.read('AndroidManifest.xml')
    offset = u16(raw, 2)
    nodes = []
    package = None
    while offset < len(raw):
        kind, header, size = chunkinfo(raw, offset)
        c = raw[offset:offset+size]
        if kind == STRINGS:
            pool = StringPool(c)
        if kind == START:
            tag = pool.values[u32(c, 20)]
            attrs = {}
            for i in range(u16(c, 28)):
                pos = 16 + u16(c, 24) + 20*i
                value = u32(c, pos+16)
                attrs[pool.values[u32(c, pos+4)]] = pool.values[value] if c[pos+15] == 3 else value
            if tag == 'manifest':
                package = attrs['package']
            if tag in ('activity', 'activity-alias'):
                nodes.append((tag, attrs))
        offset += size
    assert package == 'com.android.tv.settings'
    def full(name):
        return package+name if name.startswith('.') else package+'.'+name if '.' not in name else name
    cache = {}
    def cls(name):
        if name not in cache:
            found = list(root.glob('smali*/'+name.replace('.', '/')+'.smali'))
            cache[name] = found[0].read_text(encoding='utf-8') if len(found) == 1 else ''
        return cache[name]
    result = []
    for kind, attrs in nodes:
        name = full(attrs['name'])
        target = full(attrs.get('targetActivity', attrs['name']))
        chain = [target]
        while len(chain) < 30:
            match = re.search(r'^\.super L([^;]+);', cls(chain[-1]), re.M)
            if not match: break
            parent = match[1].replace('/', '.')
            if parent in chain: raise ValueError('Inheritance cycle: '+name)
            chain.append(parent)
        common = 'com.android.tv.settings.TvSettingsActivity' in chain
        result.append(dict(kind=kind, name=name, target=target, enabled_manifest=attrs.get('enabled', 'DEFAULT_TRUE'),
                           exported_manifest=attrs.get('exported', 'DEFAULT_BY_FILTER'), inheritance=chain,
                           presentation='COMMON_CARD_HOST' if common else 'CUSTOM_OR_FULLSCREEN_REVIEW',
                           runtime='NOT_TESTED', deletion='NOT_AUTHORIZED_BY_ABSENCE_FROM_MENU'))
    return dict(manifest_sha256=hashlib.sha256(raw).hexdigest(), total=len(result),
                counts=dict(Counter(row['presentation'] for row in result)), components=result)


if __name__ == '__main__':
    result = inventory(Path(sys.argv[1]), Path(sys.argv[3]) if len(sys.argv)>3 else None)
    Path(sys.argv[2]).write_text(json.dumps(result, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')
    print(json.dumps({key:result[key] for key in ('total','counts','manifest_sha256')}))
