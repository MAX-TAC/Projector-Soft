"""Verify that exact APK packaging leaves every stock component and payload intact."""
import re
import struct
import sys
import zipfile
from pathlib import Path

from patch_8054_unified_manifest import ACTIVITIES, DISABLED, PREFIX


def dex_classes(dex):
    def word(offset):
        return struct.unpack_from('<I',dex,offset)[0]

    strings, types = word(0x3c), word(0x44)
    count, definitions = word(0x60), word(0x64)
    result = set()
    for index in range(count):
        cls = word(definitions + 32*index)
        symbol = word(types + 4*cls)
        position = word(strings + 4*symbol)
        while dex[position] & 0x80:
            position += 1
        position += 1
        end = dex.index(0,position)
        result.add(dex[position:end].decode('ascii'))
    return result


def without_version(lines):
    return [line for line in lines if 'A: android:versionCode(' not in line]


def verify_manifest(stock, module):
    lines = module.splitlines()
    stock_lines = stock.splitlines()
    additions = {}
    for name in [name for name, _ in ACTIVITIES] + [name for _, name in DISABLED]:
        indexes = [i for i, line in enumerate(lines)
                   if f'A: android:name(0x01010003)="{PREFIX}{name}"' in line]
        if len(indexes) != 1:
            raise ValueError('Missing or duplicated MOD component ' + name)
        begin = indexes[0] - 1
        while begin>=0 and lines[begin].startswith('        '):
            begin-=1
        if not re.match(r'^      E: (activity|receiver|service) ', lines[begin]):
            raise ValueError('Wrong manifest component node for ' + name)
        end = begin + 1
        while end < len(lines) and lines[end].startswith('        '):
            end += 1
        additions[name] = '\n'.join(lines[begin:end])
        del lines[begin:end]
    # New alias is a shortcut to the already-modified MainSettings. It must
    # not replace/disable original OEM activities or take the Chinese UI away.
    alias = 'com.android.tv.settings.mod.SettingsLauncher'
    matches = [i for i, line in enumerate(lines)
               if 'android:name(0x01010003)="' + alias + '"' in line]
    if len(matches) != 1:
        raise ValueError('Missing or duplicated TvSettingsPlus MOD launcher alias')
    alias_start = matches[0] - 1
    while alias_start >= 0 and lines[alias_start].startswith('        '):
        alias_start -= 1
    if not re.match(r'^      E: activity-alias ', lines[alias_start]):
        raise ValueError('MOD launcher is not an activity-alias')
    alias_end = alias_start + 1
    while alias_end < len(lines) and lines[alias_end].startswith('        '):
        alias_end += 1
    alias_node = '\n'.join(lines[alias_start:alias_end])
    for item in ('com.android.tv.settings.MainSettings',
                 'android.intent.action.MAIN',
                 'android.intent.category.LAUNCHER',
                 'android.intent.category.LEANBACK_LAUNCHER',
                 'TvSettingsPlus MOD', 'android:targetActivity',
                 'android:icon', 'android:banner',
                 '0x7f08022e', '0x7f080142'):
        if item not in alias_node:
            raise ValueError('MOD launcher alias missing ' + item)
    del lines[alias_start:alias_end]
    if without_version(lines) != without_version(stock_lines):
        raise ValueError('Original manifest entries or filters changed')
    main = next(i for i, line in enumerate(stock_lines)
                if 'android:name(0x01010003)="com.android.tv.settings.MainSettings"' in line)
    theme = next((line.strip() for line in stock_lines[max(0,main-5):main+5]
                  if 'android:theme(' in line),None)
    if theme is None:
        raise ValueError('Missing stock MainSettings theme')
    for name, _ in ACTIVITIES:
        node = additions[name]
        if 'E: activity ' not in node or not re.search(r'android:exported.*0xffffffff',node):
            raise ValueError('Menu Activity not directly launchable: ' + name)
        if theme not in node:
            raise ValueError('Menu Activity does not share the stock theme: ' + name)
        if 'E: intent-filter' in node:
            raise ValueError('Unexpected implicit route for ' + name)
    for kind, name in DISABLED:
        node = additions[name]
        if not re.search(r'android:enabled[^\n]*0xffffffff$',node,re.M):
            raise ValueError('Guarded recovery component disabled: ' + name)
        if not re.search(r'android:exported[^\n]*0x0$',node,re.M):
            raise ValueError('Recovery must stay private: ' + name)
        if ('E: ' + kind + ' ') not in node:
            raise ValueError('Wrong recovery component type')
        if kind == 'receiver':
            for action in ('android.intent.action.BOOT_COMPLETED','android.intent.action.MY_PACKAGE_REPLACED'):
                if action not in node:raise ValueError('Missing recovery action ' + action)
            if node.count('E: action ')!=2:raise ValueError('Unexpected recovery receiver action')
        elif 'E: intent-filter' in node:
            raise ValueError('Recovery service must remain explicit')
    if any('hidden_picture_probe' in line or 'HiddenPicture' in line for line in module.splitlines()):
        raise ValueError('Retired diagnostic component still present')
    print('PASS original MainSettings, stock components and private OEM recovery; no retired diagnostic service')


def verify_payload(stock, module):
    with zipfile.ZipFile(stock) as original, zipfile.ZipFile(module) as candidate:
        unchanged = {entry for entry in original.namelist()
                     if entry != 'AndroidManifest.xml' and not entry.startswith('META-INF/')}
        dex = {name for name in unchanged if re.fullmatch(r'classes\d*\.dex', name)}
        standard = b'StockActivityRoutes' in candidate.read('classes17.dex')
        edited = {'classes13.dex','classes14.dex'} if standard else {'classes13.dex'}
        if len(dex) != 16 or any(original.read(entry) != candidate.read(entry)
                                 for entry in unchanged - edited):
            raise ValueError('Unexpected delta in original 8054 DEX/resources')
        for entry in edited:
            before, after = original.read(entry), candidate.read(entry)
            if before == after or dex_classes(before) != dex_classes(after):
                raise ValueError('Invalid original DEX class set delta: '+entry)
        extra = {name for name in candidate.namelist() if name not in original.namelist()}
        if extra != {'classes17.dex'} or candidate.testzip():
            raise ValueError('Unexpected module archive entry or invalid ZIP')
        classes = dex_classes(candidate.read('classes17.dex'))
        functional={'Lcom/android/tv/settings/projector/ProjectionActivity;'} if standard else set()
        if not classes or any(not name.startswith('Ldev/projectorsoft/tvsettings/') and name not in functional for name in classes):
            raise ValueError('Non-MOD class in module DEX; stock fixtures or libraries must not ship')
        removed=('HardwareStatusSettingsActivity','RemoteSettingsActivity','HdmiOneStatusActivity','HdmiTwoStatusActivity',
                 'BluetoothDevicesSettingsActivity','SoundDelaySettingsActivity','DeviceAboutSettingsActivity','MemcSettingsActivity',
                 'ModMainSettingsActivity','NativeRootFragment','OemPictureEnhanceHook')
        for name in removed:
            if 'Ldev/projectorsoft/tvsettings/'+name+';' in classes:
                raise ValueError('Obsolete MOD class still shipped: '+name)
        for name, _ in (() if standard else ACTIVITIES):
            descriptor = 'L' + (PREFIX + name).replace('.', '/') + ';'
            if descriptor not in classes:
                raise ValueError('DESCRIPTOR missing for ' + name)
        if any('HiddenPicture' in name for name in classes):
            raise ValueError('Retired diagnostic code still shipped')
        if standard:
            from standard_8054_routes import TARGETS
            for name in (*TARGETS,'ModSettingsActivity','LanguageInputSettingsActivity','BootAppPickerSettingsActivity',
                         'KeyboardSettingsActivity','AccountsSettingsActivity'):
                if 'Ldev/projectorsoft/tvsettings/'+name+';' in classes:raise ValueError('Compatibility fixture shipped: '+name)
            if not functional<=classes:raise ValueError('Missing unique functional Activity')
    print('PASS untouched original DEX/resources byte-identical; edited OEM DEX class sets intact:',sorted(edited))


if __name__ == '__main__':
    _, stock_apk, mod_apk, stock_tree, mod_tree = sys.argv
    with zipfile.ZipFile(mod_apk) as z, zipfile.ZipFile(stock_apk) as original:
        if b'StockActivityRoutes' in z.read('classes17.dex'):
            from patch_8054_unified_manifest import patch_unified
            from audit_8054_entrypoints import manifest
            code=manifest(mod_apk)['attrs']['versionCode']
            if z.read('AndroidManifest.xml')!=patch_unified(original.read('AndroidManifest.xml'),code):
                raise ValueError('Manifest differs from the audited complete binary contract')
            print('PASS exact audited Manifest, original component attributes, special filters and compatibility aliases')
        else:
            verify_manifest(Path(stock_tree).read_text(encoding='utf-8'),Path(mod_tree).read_text(encoding='utf-8'))
    verify_payload(stock_apk, mod_apk)
