"""Verify actual OEM observer/map/setter instructions for the 21 sector controls."""
import json
import re
import sys
from pathlib import Path


def verify(root):
    def code(name):
        paths=list(root.glob('smali*/'+name+'.smali'))
        assert len(paths)==1, name
        return paths[0].read_text(encoding='utf-8')
    def method(source,signature):
        begin=source.index('.method '+signature)
        return source[begin:source.index('.end method',begin)]
    agent='com/mediatek/tv/agent/TVMenuSettingsService'
    service=code(agent)
    mapping=method(service,'private initMapdata()V')
    registers={}; routes={}
    for line in mapping.splitlines():
        match=re.search(r'const-string(?:/jumbo)? (\w+), "([^"]+)"',line)
        if match:registers[match[1]]=match[2]
        match=re.search(r'invoke-interface \{(\w+), (\w+), (\w+)\}, Ljava/util/Map;->put',line)
        if match and match[2] in registers and match[3] in registers:
            routes[registers[match[2]]]=registers[match[3]]
    constructor=method(service,'public constructor <init>()V')
    assert 'filled-new-array/range {v3 .. v161}, [Ljava/lang/String;' in constructor
    assert '->prefKeys:[Ljava/lang/String;' in constructor
    registration=method(code(agent+'$1'),'public run()V')
    assert 'access$100(' in registration and 'registerContentObserver(' in registration
    assert '->prefKeys:[Ljava/lang/String;' in method(service,'static synthetic access$100(Lcom/mediatek/tv/agent/TVMenuSettingsService;)[Ljava/lang/String;')
    observer=method(code(agent+'$SettingObserver'),'public onChange(ZLandroid/net/Uri;)V')
    assert 'access$1100(' in observer and 'access$1300(' in observer
    assert '->updateConfigData(Ljava/lang/String;Ljava/lang/String;)V' in method(service,'static synthetic access$1300(Lcom/mediatek/tv/agent/TVMenuSettingsService;Ljava/lang/String;Ljava/lang/String;)V')
    update=method(service,'private updateConfigData(Ljava/lang/String;Ljava/lang/String;)V')
    assert 'Integer;->parseInt(Ljava/lang/String;)I' in update
    assert 'TVSettingConfig;->setConifg(Ljava/lang/String;I)I' in update
    setter=method(code('com/android/tv/settings/partnercustomizer/tvsettingservice/TVSettingConfig'),'public setConifg(Ljava/lang/String;I)I')
    assert 'MtkTvConfigBase;->setConfigValue(Ljava/lang/String;I)I' in setter
    native=method(code('com/mediatek/twoworlds/tv/MtkTvConfigBase'),'public setConfigValue(Ljava/lang/String;I)I')
    assert 'const/4 v1, 0x3' in native and '->setConfigValue(ILjava/lang/String;II)I' in native
    expected={'tv_picture_color_tune_enable':'g_fusion_picture__color_tuner_enable'}
    for color,native_color in [('red','red'),('green','green'),('blue','blue'),('cvan','cyan'),('megenta','magenta'),('yellow','yellow'),('flesh_tone','flesh')]:
        for parameter,native_parameter in [('hue','hue'),('saturation','sat'),('brightness','bri')]:
            expected[f'tv_picture_color_tune_{parameter}_{color}']=f'g_fusion_picture__color_tuner_{native_parameter}_{native_color}'
    for key,config in expected.items():
        assert routes.get(key)==config,(key,routes.get(key),config)
        assert re.search(r'const-string v(?:8[7-9]|9\d|10[0-8]), "'+re.escape(key)+'"',constructor),key
    return expected


if __name__=='__main__':
    routes=verify(Path(sys.argv[1]))
    print(json.dumps({'observer_to_native_routes':routes,'isUpdate':3,'java_wrapper_return_is_not_native_result':True},indent=2))
    print('PASS 21 color-sector routes + independent enable, actual observer/map/setter instructions')
