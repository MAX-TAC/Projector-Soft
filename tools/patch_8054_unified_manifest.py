"""Append UI and guarded system-UID recovery to the original 8054 manifest."""
from patch_axml_compat_aliases import (
    END, NO, RESMAP, START, STRINGS, XML, StringPool, attr, chunkinfo, endnode,
    p32, refattr, startnode, u16, u32,
)
from patch_axml_version import change_version_code

PREFIX = 'dev.projectorsoft.tvsettings.'
ACTIVITIES = (
    ('NetworkSettingsActivity', 'Wi-Fi и сеть'),
    ('BluetoothSettingsActivity', 'Bluetooth'),
    ('SourcesSettingsActivity', 'Источники'),
    ('ProjectionSettingsActivity', 'Проекция'),
    ('PictureSettingsActivity', 'Изображение'),
    ('SoundSettingsActivity', 'Звук'),
    ('AppsSettingsActivity', 'Приложения'),
    ('SystemSettingsActivity', 'Настройки устройства'),
    ('HdmiCecSettingsActivity', 'HDMI-CEC'),
    ('EqualizerSettingsActivity', 'Эквалайзер и звуковые профили'),
    ('ProjectorPowerSettingsActivity', 'Питание'),
    ('ColorTemperatureSettingsActivity', 'Цветовая температура'),
    ('ColorTunerSettingsActivity', 'Цветокоррекция'),
    ('ScreensaverSettingsActivity', 'Заставка'),
)
DISABLED = (('receiver', 'KuSourceRecoveryBootReceiver'), ('service', 'KuSourceRecoveryService'))


def patch_unified(data, version):
    if version >= 250 and version != 300:
        return patch_standard(data, version)
    if u16(data, 0) != XML or u32(data, 4) != len(data):
        raise ValueError('Invalid original 8054 manifest')
    offset = u16(data, 2)
    chunks = []
    pool = None
    resource_map = None
    while offset < len(data):
        kind, header, size = chunkinfo(data, offset)
        chunk = data[offset:offset + size]
        if kind == STRINGS:
            pool = StringPool(chunk)
        elif kind == RESMAP:
            resource_map = [u32(chunk, i) for i in range(header, size, 4)]
        chunks.append((kind, chunk))
        offset += size
    if pool is None or resource_map is None:
        raise ValueError('Missing stock manifest resources')
    android = pool.lookup['http://schemas.android.com/apk/res/android']
    for key in ('name', 'label', 'enabled', 'exported', 'icon', 'banner', 'theme', 'targetActivity', 'process'):
        index = pool.lookup[key]
        if index >= len(resource_map) or not resource_map[index]:
            raise ValueError('Missing Android resource-map attribute: ' + key)
    application = [i for i, (kind, chunk) in enumerate(chunks)
                   if kind == END and pool.values[u32(chunk, 20)] == 'application']
    if len(application) != 1:
        raise ValueError('Expected one stock application')
    if any(PREFIX + name in pool.lookup for name, _ in ACTIVITIES):
        raise ValueError('Already patched manifest or conflicting class name')

    themes = []
    for kind, chunk in chunks:
        if kind != START or pool.values[u32(chunk, 20)] != 'activity':
            continue
        attrs = {}
        for i in range(u16(chunk, 28)):
            start = 16 + u16(chunk, 24) + i * u16(chunk, 26)
            if u32(chunk, start) == android:
                attrs[pool.values[u32(chunk, start + 4)]] = (chunk[start + 15], u32(chunk, start + 16))
        name = attrs.get('name')
        if name and pool.values[name[1]] == 'com.android.tv.settings.MainSettings':
            theme = attrs.get('theme')
            if theme and theme[0] == 1:
                themes.append(theme[1])
    if len(themes) != 1:
        raise ValueError('Exact stock MainSettings theme unavailable')

    def attributes(name, exported, enabled):
        return [attr(android, pool.index('name'), pool.index(PREFIX + name)),
                attr(android, pool.index('exported'), exported),
                attr(android, pool.index('enabled'), enabled)]

    extension = b''
    activity = pool.index('activity')
    for name, label in ACTIVITIES:
        attrs = attributes(name, True, True)
        attrs.append(attr(android, pool.index('label'), pool.index(label)))
        attrs.append(refattr(android, pool.index('theme'), themes[0]))
        extension += startnode(activity, attrs)
        extension += endnode(activity)
    for tag, name in DISABLED:
        node = pool.index(tag)
        extension += startnode(node, attributes(name, False, True))
        if tag == 'receiver':
            intent_filter = pool.index('intent-filter')
            action = pool.index('action')
            extension += startnode(intent_filter)
            for value in ('android.intent.action.BOOT_COMPLETED',
                          'android.intent.action.MY_PACKAGE_REPLACED'):
                extension += startnode(action, [attr(android, pool.index('name'),pool.index(value))])
                extension += endnode(action)
            extension += endnode(intent_filter)
        extension += endnode(node)

    # One new explicit launcher shortcut, not an extra APK or a rewrite of
    # the original MainSettings. Asset IDs are verified against exact-8054
    # resources.arsc: ic_settings_launcher_icon / ic_launcher_banner_settings.
    # This does NOT globally intercept KEYCODE_SETTINGS from the OEM key service.
    alias_name = 'com.android.tv.settings.mod.SettingsLauncher'
    alias_tag = pool.index('activity-alias')
    filter_tag = pool.index('intent-filter')
    action_tag = pool.index('action')
    category_tag = pool.index('category')
    alias_attrs = [
        attr(android, pool.index('name'), pool.index(alias_name)),
        attr(android, pool.index('targetActivity'),
             pool.index('com.android.tv.settings.MainSettings')),
        attr(android, pool.index('enabled'), True),
        attr(android, pool.index('exported'), True),
        attr(android, pool.index('label'), pool.index('TvSettingsPlus MOD')),
        refattr(android, pool.index('icon'), 0x7f08022e),
        refattr(android, pool.index('banner'), 0x7f080142),
    ]
    extension += startnode(alias_tag, alias_attrs)
    extension += startnode(filter_tag)
    extension += startnode(action_tag, [
        attr(android, pool.index('name'), pool.index('android.intent.action.MAIN'))
    ])
    extension += endnode(action_tag)
    for category in ('android.intent.category.LAUNCHER',
                     'android.intent.category.LEANBACK_LAUNCHER'):
        extension += startnode(category_tag, [
            attr(android, pool.index('name'), pool.index(category))
        ])
        extension += endnode(category_tag)
    extension += endnode(filter_tag)
    # The physical Settings key (keyCode=307) is routed by PhoneWindowManager
    # to FloatMenuService, NOT via android.settings.SETTINGS. Do not hijack the
    # standard implicit Settings action as an ineffective remote-key workaround.
    extension += endnode(alias_tag)

    rebuilt = [pool.output() if kind == STRINGS else chunk for kind, chunk in chunks]
    rebuilt.insert(application[0], extension)
    updated = bytearray(data[:u16(data, 2)] + b''.join(rebuilt))
    p32(updated, 4, len(updated))
    return change_version_code(bytes(updated), 1, version)


def patch_standard(data, version):
    """Change only audited action ownership; preserve every STOCK component contract."""
    from standard_8054_routes import MAIN, PROJECTION, TARGETS, MOVE_ACTIONS, ADD_ACTIONS
    offset=u16(data,2); chunks=[]; pool=None
    while offset<len(data):
        kind,_,size=chunkinfo(data,offset); chunk=data[offset:offset+size]
        if kind==STRINGS: pool=StringPool(chunk)
        chunks.append((kind,chunk)); offset+=size
    if pool is None: raise ValueError('Missing STOCK string pool')
    android=pool.lookup['http://schemas.android.com/apk/res/android']
    def value(c,key):
        for i in range(u16(c,28)):
            pos=16+u16(c,24)+20*i
            if pool.values[u32(c,pos+4)]==key:
                return pool.values[u32(c,pos+16)] if c[pos+15]==3 else u32(c,pos+16)
        return None
    def tag(c):return pool.values[u32(c,20)]
    def named(node,name):
        t=pool.index(node);return startnode(t,[attr(android,pool.index('name'),pool.index(name))])+endnode(t)
    def intent(action,categories=('android.intent.category.DEFAULT',)):
        t=pool.index('intent-filter');return startnode(t)+named('action',action)+b''.join(named('category',c) for c in categories)+endnode(t)
    # Read full component spans, without reparsing/re-emitting any unmodified node.
    spans={}; depth=0; begin=None; name=None
    for i,(kind,c) in enumerate(chunks):
        if kind==START:
            if tag(c) in ('activity','activity-alias','service','receiver','provider'):
                if begin is not None: raise ValueError('Nested component')
                begin=i;name=value(c,'name');depth=0
            if begin is not None:depth+=1
        elif kind==END and begin is not None:
            depth-=1
            if depth==0:spans[name]=(begin,i);begin=None
    required=set(TARGETS.values())-{PROJECTION}
    if not required<=spans.keys():raise ValueError('Missing audited STOCK component')
    replacements={}; removed=set()
    for name,(first,last) in spans.items():
        original=chunks[first:last+1]; new=[];i=0
        while i<len(original):
            kind,c=original[i]
            if kind==START and tag(c)=='intent-filter':
                j=i+1
                while not (original[j][0]==END and tag(original[j][1])=='intent-filter'):j+=1
                block=original[i:j+1];filtered=[];k=0
                while k<len(block):
                    bk,bc=block[k]
                    if bk==START and tag(bc)=='action' and value(bc,'name') in MOVE_ACTIONS:
                        action=value(bc,'name')
                        if MOVE_ACTIONS[action]!=name:
                            if block[k+1][0]!=END:raise ValueError('Unexpected action structure')
                            k+=2;continue
                    filtered.append((bk,bc));k+=1
                if any(bk==START and tag(bc)=='action' for bk,bc in filtered):new+=filtered
                i=j+1;continue
            new.append((kind,c));i+=1
        # Add each moved action only if it was not already on this target.
        existing={value(c,'name') for k,c in new if k==START and tag(c)=='action'}
        additions=[a for a,t in MOVE_ACTIONS.items() if t==name]+ADD_ACTIONS.get(name,[])
        extra=b''.join(intent(a) for a in additions if a not in existing)
        # Original MainSettings already has LEANBACK_LAUNCHER. Add only the phone
        # launcher category route, rather than a second TV launcher icon.
        if name==MAIN:extra+=intent('android.intent.action.MAIN',('android.intent.category.LAUNCHER',))
        replacements[first]=b''.join(c for _,c in new[:-1])+extra+new[-1][1]
        removed.update(range(first+1,last+1))
    extension=b''
    main=chunks[spans[MAIN][0]][1];theme=value(main,'theme')
    if theme is None:raise ValueError('Missing MainSettings theme')
    t=pool.index('activity')
    extension+=startnode(t,[attr(android,pool.index('name'),pool.index(PROJECTION)),
        attr(android,pool.index('exported'),True),attr(android,pool.index('enabled'),True),
        attr(android,pool.index('label'),pool.index('Проекция')),refattr(android,pool.index('theme'),theme)])+endnode(t)
    alias=pool.index('activity-alias')
    for old,target in {**{PREFIX+n:t for n,t in TARGETS.items()},'com.android.tv.settings.mod.SettingsLauncher':MAIN}.items():
        if old in spans:raise ValueError('Already patched')
        extension+=startnode(alias,[attr(android,pool.index('name'),pool.index(old)),
            attr(android,pool.index('targetActivity'),pool.index(target)),
            attr(android,pool.index('exported'),True),attr(android,pool.index('enabled'),True)])+endnode(alias)
    # Preserve the same guarded recovery, including its private receivers.
    for node,name in DISABLED:
        t=pool.index(node);extension+=startnode(t,[attr(android,pool.index('name'),pool.index(PREFIX+name)),
            attr(android,pool.index('exported'),False),attr(android,pool.index('enabled'),True)])
        if node=='receiver':
            f=pool.index('intent-filter');extension+=startnode(f)
            extension+=named('action','android.intent.action.BOOT_COMPLETED')+named('action','android.intent.action.MY_PACKAGE_REPLACED')+endnode(f)
        extension+=endnode(t)
    rebuilt=[]
    for i,(kind,c) in enumerate(chunks):
        if i in removed:continue
        if kind==END and tag(c)=='application':rebuilt.append(extension)
        rebuilt.append(pool.output() if kind==STRINGS else replacements.get(i,c))
    result=bytearray(data[:u16(data,2)]+b''.join(rebuilt));p32(result,4,len(result))
    return change_version_code(bytes(result),1,version)
