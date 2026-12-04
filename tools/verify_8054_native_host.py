"""Fail closed when a native UI link does not match the original 8054 ABI."""
import sys
from pathlib import Path

root = Path(sys.argv[1])


def stock(name):
    matches = list(root.glob(f'smali*/{name}.smali'))
    if len(matches) != 1:
        raise ValueError('Missing or duplicated stock type ' + name)
    return matches[0].read_text(encoding='utf-8')


prefix = 'com/android/tv/settings/'
required = {
    'com/mediatek/twoworlds/tv/MtkTvConfig': ['getInstance()Lcom/mediatek/twoworlds/tv/MtkTvConfig;'],
    'com/mediatek/twoworlds/tv/MtkTvConfigBase': [
        'getMinMaxConfigValue(Ljava/lang/String;)I', 'getConfigValue(Ljava/lang/String;)I',
        'isConfigEnabled(Ljava/lang/String;)I', 'setConfigValue(Ljava/lang/String;I)I',
        'getMinValue(I)I', 'getMaxValue(I)I'],
    prefix+'system/SecurityFragment': [
        '.method private refresh()V',
        'restricted_profile_group',
        '.method public onCreate(Landroid/os/Bundle;)V'],
    prefix+'partnercustomizer/picture/PictureModeFragment': [
        '.method private getEntries()V',
        'picture_mode_hdr10', 'picture_mode_hlg', 'picture_mode_fmm_sdr',
        'picture_mode_aipq', 'g_video__vid_pic_hdr10_min_max'],
    prefix+'TvSettingsActivity': [
        '.super Landroidx/fragment/app/FragmentActivity;',
        '<init>()V', 'isStartupVerificationRequired()Z',
        'createSettingsFragment()Landroidx/fragment/app/Fragment;'],
    prefix+'SettingsPreferenceFragment': [
        '.super Landroidx/leanback/preference/LeanbackPreferenceFragmentCompat;',
        '<init>()V', 'getPageId()I', 'onViewCreated(Landroid/view/View;Landroid/os/Bundle;)V'],
    prefix+'overlay/FlavorUtils': [
        'getFeatureFactory(Landroid/content/Context;)Lcom/android/tv/settings/overlay/FeatureFactory;'],
    prefix+'overlay/FeatureFactory': [
        'getSettingsFragmentProvider()Lcom/android/tv/settings/SettingsFragmentProvider;'],
    prefix+'SettingsFragmentProvider': [
        'newSettingsFragment(Ljava/lang/String;Landroid/os/Bundle;)Landroidx/fragment/app/Fragment;'],
    prefix+'connectivity/NetworkActivity': [
        'Lcom/android/tv/settings/connectivity/NetworkFragment;'],
    prefix+'device/apps/AppsActivity': [
        'Lcom/android/tv/settings/device/apps/AppsFragment;'],
    'com/android/tv/twopanelsettings/TwoPanelSettingsFragment': [
        'onCreatePreviewFragment(Landroidx/fragment/app/Fragment;Landroidx/preference/Preference;)Landroidx/fragment/app/Fragment;',
        'onPreferenceStartFragment(Landroidx/preference/PreferenceFragmentCompat;Landroidx/preference/Preference;)Z'],
    'com/android/tv/twopanelsettings/TwoPanelSettingsFrameLayout': [
        '.super Landroid/widget/FrameLayout;', '<init>(Landroid/content/Context;)V'],
    'androidx/preference/PreferenceGroupAdapter': ['getItem(I)Landroidx/preference/Preference;'],
    'androidx/recyclerview/widget/RecyclerView': [
        'getChildAdapterPosition(Landroid/view/View;)I',
        'addOnChildAttachStateChangeListener(Landroidx/recyclerview/widget/RecyclerView$OnChildAttachStateChangeListener;)V'],
    'androidx/fragment/app/FragmentManager': [
        'registerFragmentLifecycleCallbacks(Landroidx/fragment/app/FragmentManager$FragmentLifecycleCallbacks;Z)V',
        'unregisterFragmentLifecycleCallbacks(Landroidx/fragment/app/FragmentManager$FragmentLifecycleCallbacks;)V'],
    'androidx/fragment/app/FragmentManager$FragmentLifecycleCallbacks': [
        'onFragmentPreCreated(Landroidx/fragment/app/FragmentManager;Landroidx/fragment/app/Fragment;Landroid/os/Bundle;)V'],
    'androidx/leanback/preference/LeanbackPreferenceDialogFragmentCompat': [
        'getPreference()Landroidx/preference/DialogPreference;'],
    'androidx/preference/PreferenceDialogFragmentCompat': [
        'getPreference()Landroidx/preference/DialogPreference;'],
    'androidx/preference/DialogPreference': [
        'getDialogTitle()Ljava/lang/CharSequence;', 'setDialogTitle(Ljava/lang/CharSequence;)V'],
    'androidx/preference/SeekBarPreference': [
        'onBindViewHolder(Landroidx/preference/PreferenceViewHolder;)V', 'setShowSeekBarValue(Z)V'],
}
for name, invariants in required.items():
    code=stock(name)
    for contract in invariants:
        lines=[line for line in code.splitlines() if contract in line]
        if not lines:
            raise ValueError(f'{name}: missing {contract}')
        if '(' in contract and name not in (prefix+'SettingsPreferenceFragment',prefix+'TvSettingsActivity'):
            if not any(line.startswith('.method') for line in lines):
                raise ValueError(f'{name}: signature is an invoke only {contract}')
    declaration=code.splitlines()[0]
    if ('final' in declaration.split()) and name in (prefix+'TvSettingsActivity',prefix+'SettingsPreferenceFragment'):
        raise ValueError('Stock host cannot be subclassed: '+name)
stock(prefix+'connectivity/NetworkFragment')
stock(prefix+'device/apps/AppsFragment')
inputs = stock(prefix+'partnercustomizer/inputs/InputsFragment')
handler_start = inputs.index('.method public onPreferenceTreeClick(Landroidx/preference/Preference;)Z')
handler = inputs[handler_start:inputs.index('.end method', handler_start)]
for signature in ('CompatibleApis;->setHdmiCecControlEnabled(Z)V',
                  'CompatibleApis;->setHdmiCecAutoWakeupEnabled(Z)V',
                  'CompatibleApis;->setHdmiCecAutoDeviceOffEnabled(Z)V',
                  'MtkTvCecAnBase;->setEarcEnable(Z)I'):
    if signature not in handler:
        raise ValueError('Missing stock HDMI callback: ' + signature)
source = stock('com/mediatek/twoworlds/tv/MtkTvInputSource')
source_base = stock('com/mediatek/twoworlds/tv/MtkTvInputSourceBase')
if 'getInstance()Lcom/mediatek/twoworlds/tv/MtkTvInputSource;' not in source:
    raise ValueError('Missing OEM input manager')
if '.method public getCurrentInputSourceName()Ljava/lang/String;' not in source_base:
    raise ValueError('Missing OEM active input reader')
config = stock(prefix+'partnercustomizer/tvsettingservice/TVSettingConfig')
begin = config.index('.method public isConfigEnabled(Ljava/lang/String;)Z')
enabled = config[begin:config.index('.end method', begin)]
for token in ('MtkTvConfigBase;->isConfigEnabled(Ljava/lang/String;)I',
              'if-nez p0, :cond_0', 'const/4 p0, 0x1', 'const/4 p0, 0x0'):
    if token not in enabled:
        raise ValueError('Changed native enabled return-code contract: ' + token)
base = stock('com/mediatek/twoworlds/tv/MtkTvConfigBase')
for method, tokens in [('getMinValue(I)I', ['0xffff', 'int-to-short']),
                       ('getMaxValue(I)I', ['-0x10000', 'shr-int/lit8', 'int-to-short'])]:
    begin = base.index('.method public static ' + method)
    code = base[begin:base.index('.end method', begin)]
    if any(token not in code for token in tokens):
        raise ValueError('Changed native signed min/max contract')
for path in ('partnercustomizer/timer/TimerFragment','partnercustomizer/network/NetworkWakeConfigsFragment'):
    code=stock(prefix+path)
    if '.super Lcom/android/tv/settings/SettingsPreferenceFragment;' not in code or '.method public constructor <init>()V' not in code:
        raise ValueError('Missing embeddable OEM fragment: '+path)
network=stock(prefix+'partnercustomizer/network/NetworkWakeConfigsFragment')
for call in ('setEnableWoWL(Z)Z','setEnableWol(Z)Z','setEnableWoPacket(Z)Z'):
    if 'MtkNetworkManager;->'+call not in network:
        raise ValueError('Missing original network wake callback: '+call)
picture=stock(prefix+'partnercustomizer/picture/PictureModeFragment')
for token in ('getEntriesValue([Ljava/lang/String;I)[Ljava/lang/String;', 'add-int v2, p2, v1',
              'picture_mode_hlg','picture_mode_hdr10plus','picture_mode_hdr10',
              'g_video__vid_pic_hlg_min_max','g_video__vid_pic_hdr10plus_min_max','g_video__vid_pic_hdr10_min_max'):
    if token not in picture:
        raise ValueError('Changed original HDR picture catalog: '+token)
for key in ('connected_inputs','standby_inputs','disconnected_inputs','tv_input_hdmi_edid_version'):
    if '"'+key+'"' not in inputs:
        raise ValueError('Changed OEM CEC presentation key: '+key)
print('PASS exact stock host, HDMI callbacks, HDR catalogs, timer/network fragments and shared MediaTek SDK contracts')

# New controls use only these complete exact-stock callbacks, not guessed properties.
def method_body(code, declaration):
    start=code.index('.method '+declaration)
    return code[start:code.index('.end method',start)]
projector=prefix+'uicustom/floatmenu/controller/projector/'
for owner,callback,key,inverted in [
    ('KeystoneSettingsSecondaryController','setPowerOnAutoKeystone','persist.rjpj.autokeystone.poweron',False),
    ('FocusSettingsSecondaryController','setAccurateFocus','persist.rjpj.tof.autofocus',True)]:
    code=stock(projector+owner)
    constructor=method_body(code,'public constructor <init>()V')
    assert 'BaseSubMenuController;-><init>()V' in constructor
    body=method_body(code,'private '+callback+'(Z)V')
    assert '"'+key+'"' in body
    assert ('xor-int/lit8 p1, p1, 0x1' in body)==inverted
    calls=[line.strip() for line in body.splitlines() if line.strip().startswith('invoke-')]
    assert len(calls)==2 and 'String;->valueOf(I)' in calls[0] and 'SystemPropertiesUtil;->set(Ljava/lang/String;Ljava/lang/String;)V' in calls[1],calls
    assert '->reset' not in body and 'getActivity' not in body
    print('PASS exact projection callback',callback,key,'inverted' if inverted else 'direct')
earc=stock(prefix+'partnercustomizer/sound/EarcFragment')
body=method_body(earc,'private onPfTreeClick(Landroidx/preference/Preference;Ljava/lang/String;)V')
sequence=['EarcFragment;->setEarcEnable(Z)V','CompatibleApis;->setHdmiCecControlEnabled(Z)V','PreferenceConfigUtils;->putSettingValueInt(Landroid/content/ContentResolver;Ljava/lang/String;I)V']
positions=[body.index(token) for token in sequence];assert positions==sorted(positions)
assert '"sound_earc"' in body
assert 'MtkTvCecAnBase;->setEarcEnable(Z)I' in method_body(earc,'private setEarcEnable(Z)V')
cec=stock('com/mediatek/twoworlds/tv/MtkTvCecAnBase');assert '.method public setEarcEnable(Z)I' in cec
pairer=stock(prefix+'accessories/BluetoothDevicePairer')
for signature in ('constructor <init>(Landroid/content/Context;Lcom/android/tv/settings/accessories/BluetoothDevicePairer$EventListener;)V','start()V','disableAutoPairing()V','getAvailableDevices()Ljava/util/List;','getStatus()I','getTargetDevice()Landroid/bluetooth/BluetoothDevice;','startPairing(Landroid/bluetooth/BluetoothDevice;)V','dispose()V'):
    assert '.method public '+signature in pairer,signature
listener=stock(prefix+'accessories/BluetoothDevicePairer$EventListener');assert '.method public abstract statusChanged()V' in listener
body=method_body(pairer,'public disableAutoPairing()V');assert '->mAutoMode:Z' in body and 'invoke-' not in body
print('PASS exact eARC driver/CEC/provider order and Bluetooth HID/A2DP engine ABI')

compatible=stock('com/mediatek/support/androidversioncompatiblelib/CompatibleApis')
for signature in ('isHdmiCecControlEnabled()Z','setHdmiCecControlEnabled(Z)V'):
    assert '.method public '+signature in compatible,signature
print('PASS exact CEC service read/write ABI (not merely a saved Global flag)')

for path in ('device/display/daydream/DaydreamFragment','device/displaysound/MatchContentFrameRateFragment','partnercustomizer/power/PowerFragment'):
    code=stock(prefix+path)
    assert '.super Lcom/android/tv/settings/SettingsPreferenceFragment;' in code,path
    assert '.method public constructor <init>()V' in code,path
rate=stock(prefix+'device/displaysound/MatchContentFrameRateFragment')
for token in ('"match_content_frame_rate"','Settings$Secure;->putInt','match_content_frame_rate_seamless','match_content_frame_rate_non_seamless','match_content_frame_rate_never'):
    assert token in rate,token
dream=stock(prefix+'device/display/daydream/DaydreamFragment')
for token in ('"activeDream"','"dreamTime"','"dreamNow"','->setActiveDream(Ljava/lang/String;)V','->setDreamTime(I)V'):
    assert token in dream,token
power=stock(prefix+'partnercustomizer/power/PowerFragment')
for token in ('"power_sleep_timer"','"tv_timer_sleep_timer_entry_values"','->setSleepTimerType()V','"power_switch_off_timer"','SwitchOffTimerService;'):
    assert token in power,token
print('PASS stock Dream/frame-rate/power fragment constructors and real callbacks')

assert 'ic_wifi_4_white:I = 0x7f080263' in stock(prefix+'R$drawable')
config=stock(prefix+'partnercustomizer/tvsettingservice/TVSettingConfig')
body=method_body(config,'public setAutoSleepValue(ILandroid/content/Context;)V')
assert '"attentive_timeout"' in body and 'Settings$Secure;->putInt' in body
service=stock(prefix+'partnercustomizer/switchofftimer/SwitchOffTimerService')
assert '"android.intent.action.SCREEN_ON"' in method_body(service,'public onCreate()V')
assert '"power_switch_off_timer"' in method_body(service,'public createSwitchOffTimer()V')
assert 'mul-int/lit8 v0, v0, 0x3c' in method_body(service,'public createSwitchOffTimer()V')
receiver=stock(prefix+'partnercustomizer/switchofftimer/SwitchOffTimerService$1')
assert 'const/4 p1, 0x1' in receiver and 'Handler;->sendEmptyMessage(I)Z' in receiver
boot=stock(prefix+'partnercustomizer/tvsettingservice/TvBootupReceiver')
print('PASS stock Wi-Fi icon, attentive_timeout, SCREEN_ON counter route; cold-boot direct call in TvBootupReceiver:', 'SwitchOffTimerService;->bootup' in boot)
