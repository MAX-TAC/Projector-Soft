package com.android.tv.settings.device.display.daydream;

/** Test-only callback fixture, excluded from the production module DEX. */
public final class DaydreamFragment extends com.android.tv.settings.SettingsPreferenceFragment {
    public int callbacks;
    public boolean accept=true;
    @Override public int getPageId(){return 0;}
    @Override public void onCreatePreferences(android.os.Bundle state,String root){
        androidx.preference.PreferenceScreen screen=getPreferenceManager().createPreferenceScreen(requireContext());
        screen.setTitle("Daydream");setPreferenceScreen(screen);
        for(String key:new String[]{"activeDream","dreamTime"}) {
            androidx.preference.ListPreference pref=new androidx.preference.ListPreference(requireContext());
            pref.setKey(key);pref.setPersistent(false);
            pref.setOnPreferenceChangeListener((p,value)->{callbacks++;return accept;});screen.addPreference(pref);
        }
    }
}
