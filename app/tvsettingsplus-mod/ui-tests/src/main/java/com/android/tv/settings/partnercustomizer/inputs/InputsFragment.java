package com.android.tv.settings.partnercustomizer.inputs;

import android.os.Bundle;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import com.android.tv.settings.SettingsPreferenceFragment;

/** Provides the stock fragment shape for navigation tests. */
public final class InputsFragment extends SettingsPreferenceFragment {
    public int callbacks;
    @Override public int getPageId() { return 0; }

    @Override public void onCreatePreferences(Bundle state, String rootKey) {
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(requireContext());
        screen.setTitle("Входы");
        for (String key : new String[]{"hdmi_control", "tv_auto_on", "device_auto_off"}) {
            SwitchPreference toggle = new SwitchPreference(requireContext());
            toggle.setKey(key);
            toggle.setOnPreferenceChangeListener((p,value)->{callbacks++;return true;});
            screen.addPreference(toggle);
        }
        for(String key:new String[]{"connected_inputs","standby_inputs","disconnected_inputs","cec_dev_list"}) {
            PreferenceCategory category=new PreferenceCategory(requireContext());category.setKey(key);
            screen.addPreference(category);
        }
        Preference edid=new Preference(requireContext());edid.setKey("tv_input_hdmi_edid_version");screen.addPreference(edid);
        setPreferenceScreen(screen);
    }
}
