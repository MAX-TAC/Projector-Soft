package dev.projectorsoft.tvsettings;

import android.os.Bundle;
import androidx.fragment.app.FragmentActivity;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import com.android.tv.settings.partnercustomizer.inputs.InputsFragment;
import com.android.tv.settings.partnercustomizer.picture.PictureModeFragment;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class OemScreens243UiTest {
    public static class Host extends FragmentActivity {
        @Override public void onCreate(Bundle state){setTheme(androidx.leanback.R.style.Theme_Leanback);super.onCreate(state);NativeOverlayWindow.apply(this);}
    }
    public static class TimerFixture extends com.android.tv.settings.SettingsPreferenceFragment {
        @Override public int getPageId(){return 0;}
        @Override public void onCreatePreferences(Bundle state,String root){
            setPreferenceScreen(getPreferenceManager().createPreferenceScreen(requireContext()));
        }
    }
    @Test public void timerPrefersEmbeddedPreferenceFragmentAndDoesNotLaunchOldActivity() {
        org.robolectric.shadows.ShadowSystemProperties.override("ro.rjpj.machine.id","8054");
        Host host=Robolectric.buildActivity(Host.class).setup().get();
        PreferenceScreen screen=new androidx.preference.PreferenceManager(host).createPreferenceScreen(host);
        assertTrue(OemStockUserSettings.installTimerFragment(host,screen,Preference.class,TimerFixture.class.getName()));
        Preference row=screen.findPreference("projectorsoft_switch_off_timer");
        assertEquals(TimerFixture.class.getName(),row.getFragment());
        assertNull(row.getOnPreferenceClickListener());assertNull(row.getIntent());
        assertFalse(OemStockUserSettings.installTimerFragment(host,screen,Preference.class,"not.a.Fragment"));
        assertNotNull(screen.findPreference("projectorsoft_switch_off_timer"));
    }
    @Test public void cecHidesOnlyDuplicateInputPresentationAndRetainsOriginalObjectsAndCallbacks() {
        Host host=Robolectric.buildActivity(Host.class).setup().get();
        InputsFragment page=new InputsFragment();host.getSupportFragmentManager().beginTransaction().add(android.R.id.content,page).commitNow();
        PreferenceScreen screen=page.getPreferenceScreen();
        NativeOemScreens.update(page);
        assertEquals("HDMI-CEC",screen.getTitle());
        for(String key:new String[]{"connected_inputs","standby_inputs","disconnected_inputs","tv_input_hdmi_edid_version"}) {
            Preference row=screen.findPreference(key);assertNotNull(row);assertFalse(row.isVisible());
            row.setVisible(true);NativeOemScreens.updateAll(host.getSupportFragmentManager());assertFalse(row.isVisible());
        }
        assertTrue(screen.findPreference("cec_dev_list").isVisible());
        Preference control=screen.findPreference("hdmi_control");assertTrue(control.isVisible());
        assertTrue(control.callChangeListener(true));assertEquals(1,page.callbacks);
    }
    @Test public void hdrPickerKeepsKeysAndCallbacksWhileRemovingOnlySuffixes() {
        Host host=Robolectric.buildActivity(Host.class).setup().get();
        PictureModeFragment page=new PictureModeFragment();host.getSupportFragmentManager().beginTransaction().add(android.R.id.content,page).commitNow();
        Preference row=page.findPreference("16");NativeOemScreens.update(page);
        assertEquals("Пользовательский",row.getTitle());assertEquals("16",row.getKey());
        assertTrue(row.getOnPreferenceClickListener().onPreferenceClick(row));assertEquals(1,page.callbacks);
    }
    @Test public void powerUsesOriginalNetworkWakeFragmentWithoutInventingNetworkPowerOff() {
        ProjectorPowerSettingsActivity host=Robolectric.buildActivity(ProjectorPowerSettingsActivity.class).setup().get();
        NativeSections.Power page=(NativeSections.Power)host.getSupportFragmentManager().findFragmentById(android.R.id.content);
        Preference row=page.findPreference("network_wake");
        assertEquals("Пробуждение по сети",row.getTitle());
        assertEquals("com.android.tv.settings.partnercustomizer.network.NetworkWakeConfigsFragment",row.getFragment());
        assertNull(page.findPreference("network_power_off"));
    }
}
