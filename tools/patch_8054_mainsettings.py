"""Integrate the 8054 menu into the verified stock root without changing its host."""
import argparse
import difflib
import hashlib
import json
import re
from pathlib import Path

BASE = 'smali_classes13/com/android/tv/settings/'
ROOT = BASE + 'MainFragment.smali'
AUX = BASE + 'SuggestionQuickSettingPrefsContainer.smali'
ACCESSORIES = BASE + 'accessories/AccessoriesFragment.smali'
ACTIVITY = BASE + 'TvSettingsActivity.smali'
ENTRANCE = BASE + 'TvSettingsActivity$2.smali'
BASE14 = 'smali_classes14/com/android/tv/settings/'
COMMON = BASE14 + 'partnercustomizer/CommonActivity.smali'
PROVIDER = BASE14 + 'overlay/FeatureFactoryImpl$$ExternalSyntheticLambda0.smali'
ROUTES = 'Ldev/projectorsoft/tvsettings/StockActivityRoutes;'
BLUETOOTH = 'Ldev/projectorsoft/tvsettings/NativeBluetoothPage;'
BRIDGE = 'Ldev/projectorsoft/tvsettings/StockMainSettingsMenu;'
FRAGMENT = 'Landroidx/preference/PreferenceFragmentCompat;'
PREF = 'Landroidx/preference/Preference;'
GROUP = 'Landroidx/preference/PreferenceGroup;'
VIEW = 'onCreateView(Landroid/view/LayoutInflater;Landroid/view/ViewGroup;Landroid/os/Bundle;)Landroid/view/View;'
SUPER_VIEW = ('    invoke-super {p0, p1, p2, p3}, '
              'Landroidx/leanback/preference/LeanbackPreferenceFragmentCompat;->' + VIEW)
ADD = f'    invoke-virtual {{v0, v1}}, {GROUP}->addPreference({PREF})Z'


def edit(text, signature, patch):
    pattern = re.compile(r'(?ms)^\.method [^\n]*\b' + re.escape(signature) + r'\n.*?^\.end method$')
    found = list(pattern.finditer(text))
    if len(found) != 1:
        raise ValueError('Expected one exact method: ' + signature)
    match = found[0]
    return text[:match.start()] + patch(match[0]) + text[match.end():]


def assert_once(code, token):
    if code.count(token) != 1:
        raise ValueError('Changed stock anchor: ' + token)


def root_view(code):
    assert_once(code, '    .locals 1')
    assert_once(code, '->updateChannelsAndInputs()V')
    assert_once(code, SUPER_VIEW)
    assert_once(code, '    return-object p0')
    assert_once(code, '    move-result-object p0')
    if '.catch' in code or not re.search(
            re.escape(SUPER_VIEW) + r'\n\s*\n    move-result-object p0\s+return-object p0', code):
        raise ValueError('MainFragment View return no longer matches stock register/lifecycle contract')
    before = code[:code.index(SUPER_VIEW)]
    if before.count('invoke-super') or re.search(r'(?m)^\s*(?:move[-/\w]*|iget[-/\w]*|const[-/\w]*|new-instance)\s+p0\b', before):
        raise ValueError('MainFragment receiver already modified before stock View invocation')
    return code.replace(SUPER_VIEW, f'    invoke-static {{p0}}, {BRIDGE}->install({FRAGMENT})V\n\n' + SUPER_VIEW)


def auxiliary(code, key, additions):
    assert_once(code, f'const-string v1, "{key}"')
    if code.count(f'{GROUP}->addPreference({PREF})Z') != additions or code.count(ADD) < 1:
        raise ValueError('Changed original add sites for ' + key)
    prefix = code[:code.index(ADD)]
    assert_once(prefix, f'const-string v1, "{key}"')
    assert_once(prefix, f'{FRAGMENT}->getPreferenceScreen()Landroidx/preference/PreferenceScreen;')
    return code.replace(ADD, f'    invoke-static {{v0, v1}}, {BRIDGE}->addAuxiliary({GROUP}{PREF})Z', 1)


def bluetooth_rows(code):
    get_screen = f'    invoke-virtual {{p0}}, {FRAGMENT}->getPreferenceScreen()Landroidx/preference/PreferenceScreen;'
    assert_once(code, '    .locals 11')
    assert_once(code, get_screen)
    assert_once(code, '    move-result-object v0')
    assert_once(code, f'{GROUP}->findPreference(')
    if code.count(f'{GROUP}->removeAll()V') != 2 or '.catch' in code:
        raise ValueError('Unexpected exact AccessoriesFragment.updateAccessories layout')
    return code.replace(get_screen, f'    invoke-static {{p0}}, {BLUETOOTH}->deviceRows({FRAGMENT}){GROUP}')


def activity_cards(code):
    super_create = '    invoke-super {p0, p1}, Landroidx/fragment/app/FragmentActivity;->onCreate(Landroid/os/Bundle;)V'
    enter = '    const/high16 v0, 0x10b0000'
    leave = '    const v2, 0x10b0001'
    for anchor in (super_create, enter, leave):
        assert_once(code, anchor)
    # Presentation hook observes the original hierarchy; no preference or navigation callback is replaced.
    code = code.replace(super_create, super_create + '\n\n    invoke-static {p0}, '
                        'Ldev/projectorsoft/tvsettings/NativeOverlayWindow;->apply(Landroid/app/Activity;)V')
    # The card container owns the single 190 ms entry; avoid the stock second fade.
    return code.replace(enter, '    const/4 v0, 0x0').replace(leave, '    const/4 v2, 0x0')


def entrance_scene(code):
    anchor = 'Landroid/transition/TransitionManager;->go(Landroid/transition/Scene;Landroid/transition/Transition;)V'
    assert_once(code, anchor)
    return code.replace(anchor, 'Ldev/projectorsoft/tvsettings/NativeOverlayWindow;->enterScene(Landroid/transition/Scene;Landroid/transition/Transition;)V')


def common_cards(code):
    anchor='    invoke-super {p0, p1}, Landroidx/fragment/app/FragmentActivity;->onCreate(Landroid/os/Bundle;)V'
    assert_once(code,anchor)
    return code.replace(anchor,anchor+'\n\n    invoke-static {p0}, Ldev/projectorsoft/tvsettings/NativeOverlayWindow;->apply(Landroid/app/Activity;)V')


def route_creation(code):
    locals_match=re.search(r'(?m)^    \.locals (\d+)$',code)
    if not locals_match or int(locals_match[1])<1 or ROUTES in code:
        raise ValueError('Unexpected Activity register/route contract')
    insert=('\n\n    invoke-static {p0}, '+ROUTES+'->create(Landroid/app/Activity;)Landroidx/fragment/app/Fragment;'
            '\n    move-result-object v0\n    if-eqz v0, :projectorsoft_original_route\n'
            '    return-object v0\n')
    tail=code[locals_match.end():]
    # Baksmali emits a debug line record before the branch label at the SAME
    # code address. Match that ordering without dropping/moving its PC or value.
    first_line=re.match(r'\s*\.line \d+\n',tail)
    position=first_line.end() if first_line else 0
    tail=tail[:position]+'\n    :projectorsoft_original_route\n'+tail[position:]
    return code[:locals_match.end()]+insert+tail


def provider_routes(code):
    factories=('FeatureFactoryImpl','FeatureFactoryImplTwoPanel')
    found=[f for f in factories if 'Lcom/android/tv/settings/overlay/'+f+'$SettingsFragment;->newInstance(' in code]
    if len(found)!=1:raise ValueError('Unknown SettingsFragmentProvider')
    anchor='    invoke-static {p1, p2}, Lcom/android/tv/settings/overlay/'+found[0]+'$SettingsFragment;->newInstance('
    assert_once(code,anchor)
    return code.replace(anchor,'    invoke-static {p1, p2}, '+ROUTES+'->fragmentName(Ljava/lang/String;Landroid/os/Bundle;)Ljava/lang/String;\n'
        '    move-result-object p1\n\n'+anchor)


def remote_keys(code):
    if 'onKeyUp(ILandroid/view/KeyEvent;)Z' in code:raise ValueError('Existing OEM key handler needs separate audit')
    return code+f'''
.method public onKeyUp(ILandroid/view/KeyEvent;)Z
    .locals 1
    invoke-static {{p0, p1, p2}}, {ROUTES}->onKeyUp(Landroid/app/Activity;ILandroid/view/KeyEvent;)Z
    move-result v0
    if-eqz v0, :projectorsoft_original_key
    return v0
    :projectorsoft_original_key
    invoke-super {{p0, p1, p2}}, Landroidx/fragment/app/FragmentActivity;->onKeyUp(ILandroid/view/KeyEvent;)Z
    move-result v0
    return v0
.end method
'''


def modified_files(decoded):
    root = (decoded / ROOT).read_text(encoding='utf-8')
    aux = (decoded / AUX).read_text(encoding='utf-8')
    bt = (decoded / ACCESSORIES).read_text(encoding='utf-8')
    activity = (decoded / ACTIVITY).read_text(encoding='utf-8')
    if BRIDGE in root or BRIDGE in aux or BLUETOOTH in bt or 'NativeOverlayWindow;' in activity:
        raise ValueError('Original stock root already patched')
    changes = {
        ROOT: edit(root, VIEW, root_view),
        ENTRANCE: edit((decoded / ENTRANCE).read_text(encoding='utf-8'), 'onPreDraw()Z', entrance_scene),
        ACTIVITY: remote_keys(edit(activity, 'onCreate(Landroid/os/Bundle;)V', activity_cards)),
        ACCESSORIES: edit(bt, 'updateAccessories()V', bluetooth_rows),
        AUX: edit(edit(aux, 'showQuickSettings()V', lambda code: auxiliary(code, 'quick_settings', 3)),
                  'onSuggestionReady(Ljava/util/List;)V', lambda code: auxiliary(code, 'suggestions', 1)),
    }
    changes[COMMON]=remote_keys(edit((decoded/COMMON).read_text(encoding='utf-8'), 'onCreate(Landroid/os/Bundle;)V',common_cards))
    common_enter=BASE14+'partnercustomizer/CommonActivity$1.smali'
    changes[common_enter]=edit((decoded/common_enter).read_text(encoding='utf-8'),'onPreDraw()Z',entrance_scene)
    changes[PROVIDER]=edit((decoded/PROVIDER).read_text(encoding='utf-8'),
        'newSettingsFragment(Ljava/lang/String;Landroid/os/Bundle;)Landroidx/fragment/app/Fragment;',provider_routes)
    two_provider=BASE14+'overlay/FeatureFactoryImplTwoPanel$$ExternalSyntheticLambda0.smali'
    changes[two_provider]=edit((decoded/two_provider).read_text(encoding='utf-8'),
        'newSettingsFragment(Ljava/lang/String;Landroid/os/Bundle;)Landroidx/fragment/app/Fragment;',provider_routes)
    for path in (BASE+'MainSettings.smali',BASE+'device/sound/SoundActivity.smali',
                 BASE14+'partnercustomizer/picture/PictureActivity.smali',BASE14+'system/InputsActivity.smali'):
        changes[path]=edit((decoded/path).read_text(encoding='utf-8'),
            'createSettingsFragment()Landroidx/fragment/app/Fragment;',route_creation)
    return changes


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('decoded', type=Path)
    parser.add_argument('report', type=Path)
    parser.add_argument('diff', type=Path)
    args = parser.parse_args()
    changes = modified_files(args.decoded)
    evidence = {}
    diff = []
    for name, after in changes.items():
        path = args.decoded / name
        before = path.read_text(encoding='utf-8')
        evidence[name] = {'before_sha256': hashlib.sha256(before.encode()).hexdigest(),
                          'after_sha256': hashlib.sha256(after.encode()).hexdigest()}
        diff.extend(difflib.unified_diff(before.splitlines(True), after.splitlines(True),
                                        fromfile='stock/' + name, tofile='candidate/' + name))
        path.write_text(after, encoding='utf-8')
    args.diff.write_text(''.join(diff), encoding='utf-8')
    args.report.write_text(json.dumps({'edited_smali': list(changes), 'edited_dex': ['classes13.dex','classes14.dex'],
                                      'main_settings': 'STOCK_ACTIVITY_WITH_UPDATED_MAIN_FRAGMENT',
                                      'evidence': evidence}, indent=2) + '\n', encoding='utf-8')


if __name__ == '__main__':
    main()
