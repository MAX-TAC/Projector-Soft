package com.android.tv.settings.partnercustomizer.power;

/** Test-only OEM lifecycle fixture; never packaged into the Settings module DEX. */
public final class PowerFragment extends com.android.tv.settings.SettingsPreferenceFragment {
    public String timeoutAtCreation;
    @Override public int getPageId(){return 0;}
    @Override public void onCreatePreferences(android.os.Bundle state,String root){
        timeoutAtCreation=android.provider.Settings.Secure.getString(requireContext().getContentResolver(),"attentive_timeout");
        androidx.preference.PreferenceScreen screen=getPreferenceManager().createPreferenceScreen(requireContext());setPreferenceScreen(screen);
        for(String key:new String[]{"power_sleep_timer","power_switch_off_timer","power_auto_sleep","power_picture_off","power_led_switch"}){
            androidx.preference.Preference row=new androidx.preference.Preference(requireContext());row.setKey(key);row.setTitle(key);screen.addPreference(row);
        }
    }
}
