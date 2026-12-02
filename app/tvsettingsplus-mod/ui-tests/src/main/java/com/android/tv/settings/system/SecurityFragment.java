package com.android.tv.settings.system;

import android.os.Bundle;
import androidx.leanback.preference.LeanbackPreferenceFragmentCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/** Host-only fixture for the exact OEM lifecycle/refresh ABI; never packaged in Settings. */
public class SecurityFragment extends LeanbackPreferenceFragmentCompat {
    public static boolean multipleUsers, restrictedExists, currentRestricted, activeAdmins, managed;
    public int refreshes;

    @Override public void onCreatePreferences(Bundle state, String key) {
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(requireContext());
        setPreferenceScreen(screen);
        for (String name : new String[]{"unknown_sources", "manage_device_admin", "enterprise_privacy"}) {
            Preference row = new Preference(requireContext());
            row.setKey(name); screen.addPreference(row);
        }
        PreferenceCategory group = new PreferenceCategory(requireContext());
        group.setKey("restricted_profile_group"); screen.addPreference(group);
        for (String name : new String[]{"create", "pin", "exit"}) {
            Preference row = new Preference(requireContext());
            row.setKey("restricted_profile_" + name); group.addPreference(row);
        }
    }

    private void refresh() {
        refreshes++;
        findPreference("restricted_profile_group").setVisible(currentRestricted || restrictedExists || multipleUsers);
        findPreference("restricted_profile_create").setVisible(!currentRestricted && !restrictedExists && multipleUsers);
        findPreference("restricted_profile_pin").setVisible(!currentRestricted && restrictedExists);
        findPreference("restricted_profile_exit").setVisible(currentRestricted);
        findPreference("unknown_sources").setVisible(!currentRestricted);
        findPreference("manage_device_admin").setVisible(activeAdmins);
        findPreference("enterprise_privacy").setVisible(managed);
    }

    @Override public void onResume() { super.onResume(); refresh(); }
}
