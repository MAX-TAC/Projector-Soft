"""Verify observer registration and mappings, not DEX-string coincidences."""
import sys,json,re
from pathlib import Path
from verify_8054_color_tuner import verify
root=Path(sys.argv[1]);verify(root)
p=next(root.glob('smali*/com/mediatek/tv/agent/TVMenuSettingsService.smali'));s=p.read_text()
def body(sig):
 a=s.index('.method '+sig);return s[a:s.index('.end method',a)]
mapping=body('private initMapdata()V');regs={};routes={}
for line in mapping.splitlines():
 m=re.search(r'const-string(?:/jumbo)? (\w+), "([^"]+)"',line)
 if m:regs[m[1]]=m[2]
 m=re.search(r'invoke-interface \{(\w+), (\w+), (\w+)\}, Ljava/util/Map;->put',line)
 if m and m[2] in regs and m[3] in regs:routes[regs[m[2]]]=regs[m[3]]
expected={'tv_picture_advance_video_dnr':'g_video__vid_nr','tv_picture_advance_video_mpeg_nr':'g_video__vid_mpeg_nr','tv_picture_video_local_contrast_control':'g_video__vid_local_contrast','tv_picture_video_adaptive_luma_control':'g_video__vid_luma'}
constructor=body('public constructor <init>()V')
for key,value in expected.items():
 assert routes.get(key)==value,(key,routes.get(key))
 assert re.search(r'const-string v(?:75|76|78|79), "'+re.escape(key)+'"',constructor),key
for fake in ('tv_picture_advance_video_deblocking','tv_picture_video_deblocking','tv_video_deblocking'):
 assert fake not in routes and '"'+fake+'"' not in constructor,fake
print(json.dumps({'observer_to_native':expected,'deblocking_aliases_have_no_observer':True,'excluded_noise_reduction_route':routes.get('tv_picture_video_noise_reduction')},indent=2))
