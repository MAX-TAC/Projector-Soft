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
    static void update(Fragment fragment) {
        if (!(fragment instanceof PreferenceFragmentCompat)) return;
        PreferenceGroup screen=((PreferenceFragmentCompat)fragment).getPreferenceScreen();
        if(screen==null) return;
        if("com.android.tv.settings.system.development.DevelopmentFragment".equals(fragment.getClass().getName()))
            HiddenPictureProbeUi.installRecovery(fragment.requireContext(),screen);
        if(PICTURE.equals(fragment.getClass().getName())) cleanNames(screen);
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
