package com.android.tv.settings.partnercustomizer.picture;

import android.os.Bundle;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import com.android.tv.settings.SettingsPreferenceFragment;

/** Test-only OEM shape, excluded from production DEX. */
public final class PictureModeFragment extends SettingsPreferenceFragment {
    public int callbacks;
    public boolean popOnSelect;
    @Override public int getPageId(){return 0;}
    @Override public void onCreatePreferences(Bundle state,String root) {
        PreferenceScreen screen=getPreferenceManager().createPreferenceScreen(requireContext());
        Preference row=new Preference(requireContext());row.setKey("16");row.setTitle("Пользовательский (HDR10)");
        row.setOnPreferenceClickListener(p->{callbacks++;if(popOnSelect)getParentFragmentManager().popBackStack();return true;});screen.addPreference(row);setPreferenceScreen(screen);
    }
}
