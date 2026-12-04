package dev.projectorsoft.tvsettings;

import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;

/** Presentation-only adaptations. OEM keys, listeners and backend objects are preserved. */
final class NativeOemScreens {
    static final String PICTURE = "com.android.tv.settings.partnercustomizer.picture.PictureModeFragment";
    static final String CEC = "com.android.tv.settings.partnercustomizer.inputs.InputsFragment";
    static final String DREAM = "com.android.tv.settings.device.display.daydream.DaydreamFragment";
    static final String POWER = "com.android.tv.settings.partnercustomizer.power.PowerFragment";
    private static final java.util.Set<Preference> dreamBound = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<Preference,Boolean>());
    static void update(Fragment fragment) {
        if (!(fragment instanceof PreferenceFragmentCompat)) return;
        PreferenceGroup screen=((PreferenceFragmentCompat)fragment).getPreferenceScreen();
        if(screen==null) return;
        if("com.android.tv.settings.system.development.DevelopmentFragment".equals(fragment.getClass().getName()))
            HiddenPictureProbeUi.installRecovery(fragment.requireContext(),screen);
        if(PICTURE.equals(fragment.getClass().getName())) cleanNames(screen);
        if(DREAM.equals(fragment.getClass().getName())) {
            screen.setTitle("Заставка");
            for(String key:new String[]{"activeDream","dreamTime"}) {
                Preference pref=screen.findPreference(key);
                if(pref==null || dreamBound.contains(pref)) continue;
                Preference.OnPreferenceChangeListener original=pref.getOnPreferenceChangeListener();
                if(original==null) continue;
                pref.setOnPreferenceChangeListener((p,value)->{
                    boolean accepted=original.onPreferenceChange(p,value);
                    if(accepted) OemScreenTimeoutSafetyHook.respectUserScreensaver(p.getContext());
                    return accepted;
                });
                dreamBound.add(pref);
            }
        }
        if(POWER.equals(fragment.getClass().getName())) {
            screen.setTitle("Таймеры выключения");
            // Only timer UI is exposed here. Keep the original callbacks and capability filtering.
            for(String key:new String[]{"power_picture_off","power_led_switch"}) {
                Preference pref=screen.findPreference(key);
                if(pref!=null) pref.setVisible(false);
            }
            Preference sleep=screen.findPreference("power_sleep_timer");
            if(sleep!=null) sleep.setTitle("Выключить через");
            Preference off=screen.findPreference("power_switch_off_timer");
            if(off!=null) off.setTitle("Автовыключение");
        }
        if(CEC.equals(fragment.getClass().getName())) {
            screen.setTitle("HDMI-CEC");
            for(String key:new String[]{"connected_inputs","standby_inputs","disconnected_inputs","tv_input_hdmi_edid_version"}) {
                Preference pref=screen.findPreference(key);
                if(pref!=null && pref.isVisible()) pref.setVisible(false);
            }
        }
    }
    static void updateAll(FragmentManager manager) {
        if(manager==null || manager.isDestroyed()) return;
        for(Fragment fragment:manager.getFragments()) {
            update(fragment);
            if(fragment.isAdded()) updateAll(fragment.getChildFragmentManager());
        }
    }
    private static void cleanNames(PreferenceGroup group) {
        for(int i=0;i<group.getPreferenceCount();i++) {
            Preference pref=group.getPreference(i);
            CharSequence old=pref.getTitle();
            String name=OemPictureModes.displayName(old==null?null:old.toString());
            if(old!=null && !old.toString().equals(name)) pref.setTitle(name);
            if(pref instanceof PreferenceGroup) cleanNames((PreferenceGroup)pref);
        }
    }
}
