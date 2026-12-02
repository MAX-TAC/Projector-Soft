package dev.projectorsoft.tvsettings;

import android.os.Bundle;
import android.provider.Settings;
import androidx.fragment.app.FragmentActivity;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import com.android.tv.settings.system.SecurityFragment;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33, shadows={FunctionalRepairsUiTest.SerializedGlobal.class})
public class PictureProfilesAndSecurityUiTest {
    private static final String MODE_ROW = "projectorsoft_picture_read_picture_mode";
    private static final String TEMP_ROW = "projectorsoft_picture_read_picture_color_temperature";
    private PictureSettingsActivity activity;
    private NativeSections.Picture page;

    @Before public void setup() {
        org.robolectric.shadows.ShadowSystemProperties.override("ro.rjpj.machine.id", "8054");
        SecurityFragment.multipleUsers = SecurityFragment.restrictedExists = SecurityFragment.currentRestricted = false;
        SecurityFragment.activeAdmins = SecurityFragment.managed = false;
        activity = Robolectric.buildActivity(PictureSettingsActivity.class).setup().get();
        page = (NativeSections.Picture) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        store(PicturePanelState.MODE, "7"); store(PicturePanelState.TEMPERATURE, "2");
        store(PicturePanelState.HDR, "0"); store("picture_contrast", "50"); store("picture_red_gain", "5");
    }
    private void store(String key, String value) { Settings.Global.putString(activity.getContentResolver(), key, value); }
    private String read(String key) { return Settings.Global.getString(activity.getContentResolver(), key); }
    private static String[][] options(String key) {
        if (PicturePanelState.MODE.equals(key)) return new String[][]{{"User", "Standard"}, {"0", "7"}};
        return new String[][]{{"User", "Cool", "Standard", "Warm"}, {"0", "1", "2", "3"}};
    }
    private PreferenceScreen screen() { return page.getPreferenceManager().createPreferenceScreen(activity); }

    @Test public void actualPicturePageKeepsOriginalModePickerAccessibleWithoutBaseCatalog() {
        PreferenceScreen screen = screen();
        NativePicturePanel panel = new NativePicturePanel(page, screen, NativePicturePanel.Page.PICTURE,
                key -> { throw new IllegalStateException("catalog unavailable"); }, () -> "AndroidVideo");
        Preference mode = screen.findPreference(MODE_ROW);
        for (String value : new String[]{"7", "16", "0", null}) {
            store(PicturePanelState.MODE, value); panel.refresh();
            assertTrue(mode.isEnabled()); assertTrue(mode.isSelectable());
            assertEquals("com.android.tv.settings.partnercustomizer.picture.PictureModeFragment", mode.getFragment());
            assertNull(mode.getOnPreferenceChangeListener());
            assertEquals(value, read(PicturePanelState.MODE)); // rendering never selects a default
        }
    }

    @Test public void onlyUserPresetEnablesManualPictureParametersAndRefreshTracksExternalChanges() {
        PreferenceScreen screen = screen();
        NativePicturePanel panel = new NativePicturePanel(page, screen, NativePicturePanel.Page.PICTURE,
                PictureProfilesAndSecurityUiTest::options, () -> "AndroidVideo");
        Preference contrast = screen.findPreference("projectorsoft_picture_read_picture_contrast");
        assertFalse(contrast.isEnabled());
        assertTrue(screen.findPreference(MODE_ROW).isEnabled());
        store(PicturePanelState.MODE, "0"); panel.refresh(); assertTrue(contrast.isEnabled());
        store(PicturePanelState.MODE, "7"); panel.refresh(); assertFalse(contrast.isEnabled());
        assertEquals("50", read("picture_contrast"));
    }

    @Test public void temperaturePickerRemainsAvailableInFactoryPicturePresetAndRgbOnlyInUserTemperature() {
        PreferenceScreen screen = screen();
        NativePicturePanel panel = new NativePicturePanel(page, screen, NativePicturePanel.Page.COLOR,
                PictureProfilesAndSecurityUiTest::options, () -> "AndroidVideo");
        ListPreference temp = screen.findPreference(TEMP_ROW);
        Preference red = screen.findPreference("projectorsoft_picture_read_picture_red_gain");
        assertTrue(temp.isEnabled()); assertFalse(red.isEnabled());
        assertFalse(temp.callChangeListener("0")); // UI waits for actual readback
        assertEquals("0", read(PicturePanelState.TEMPERATURE));
        panel.refresh(); assertTrue(red.isEnabled());
        temp.callChangeListener("3"); panel.refresh();
        assertEquals("3", read(PicturePanelState.TEMPERATURE)); assertFalse(red.isEnabled());
        assertEquals("5", read("picture_red_gain"));
    }

    @Test public void unlistedTemperatureDoesNotDisableCatalogOrInventASelection() {
        store(PicturePanelState.TEMPERATURE, "99");
        PreferenceScreen screen = screen();
        NativePicturePanel panel = new NativePicturePanel(page, screen, NativePicturePanel.Page.COLOR,
                PictureProfilesAndSecurityUiTest::options, () -> "AndroidVideo");
        ListPreference temp = screen.findPreference(TEMP_ROW);
        assertTrue(temp.isEnabled()); assertNull(temp.getValue());
        assertEquals("99", read(PicturePanelState.TEMPERATURE));
        temp.callChangeListener("1"); panel.refresh();
        assertEquals("1", read(PicturePanelState.TEMPERATURE)); assertEquals("1", temp.getValue());
    }

    @Test public void missingMarkersOrUnknownInputStillCannotWriteThroughAnOpenTemperaturePicker() {
        for (String input : new String[]{"unknown", "AndroidVideo"}) {
            store(PicturePanelState.MODE, "unknown".equals(input) ? "7" : null);
            store(PicturePanelState.TEMPERATURE, "2");
            PreferenceScreen screen = screen();
            new NativePicturePanel(page, screen, NativePicturePanel.Page.COLOR,
                    PictureProfilesAndSecurityUiTest::options, () -> input);
            ListPreference temp = screen.findPreference(TEMP_ROW);
            assertTrue(temp.isEnabled()); temp.callChangeListener("0");
            assertEquals("2", read(PicturePanelState.TEMPERATURE));
        }
    }

    public static class SecurityHost extends FragmentActivity {
        boolean groupVisibleBeforeResume;
        @Override public void onCreate(Bundle state) {
            setTheme(androidx.leanback.R.style.Theme_Leanback); super.onCreate(state);
            NativeOverlayWindow.apply(this);
            getSupportFragmentManager().registerFragmentLifecycleCallbacks(
                new androidx.fragment.app.FragmentManager.FragmentLifecycleCallbacks() {
                    @Override public void onFragmentViewCreated(androidx.fragment.app.FragmentManager manager,
                            androidx.fragment.app.Fragment fragment, android.view.View view, Bundle saved) {
                        if (fragment instanceof SecurityFragment)
                            groupVisibleBeforeResume = ((SecurityFragment) fragment)
                                    .findPreference("restricted_profile_group").isVisible();
                    }
                }, true);
            getSupportFragmentManager().beginTransaction().replace(android.R.id.content, new SecurityFragment()).commitNow();
        }
    }
    @Test public void stockSecurityPolicyRunsBeforeFirstViewAndStillRunsOnResume() {
        SecurityHost host = Robolectric.buildActivity(SecurityHost.class).setup().get();
        SecurityFragment fragment = (SecurityFragment) host.getSupportFragmentManager().findFragmentById(android.R.id.content);
        assertFalse(host.groupVisibleBeforeResume);
        assertFalse(fragment.findPreference("restricted_profile_group").isVisible());
        assertTrue(fragment.findPreference("unknown_sources").isVisible());
        assertTrue(fragment.refreshes >= 2);
        SecurityFragment.multipleUsers = true; fragment.onPause(); fragment.onResume();
        assertTrue(fragment.findPreference("restricted_profile_create").isVisible());
        SecurityFragment.restrictedExists = true; fragment.onPause(); fragment.onResume();
        assertTrue(fragment.findPreference("restricted_profile_pin").isVisible());
        assertFalse(fragment.findPreference("restricted_profile_create").isVisible());
    }
    @Test public void availableRestrictedProfileAndAdminControlsAreNotHiddenByThePresentationHook() {
        SecurityFragment.restrictedExists = SecurityFragment.activeAdmins = SecurityFragment.managed = true;
        SecurityHost host = Robolectric.buildActivity(SecurityHost.class).setup().get();
        SecurityFragment fragment = (SecurityFragment) host.getSupportFragmentManager().findFragmentById(android.R.id.content);
        assertTrue(host.groupVisibleBeforeResume);
        assertTrue(fragment.findPreference("restricted_profile_pin").isVisible());
        assertTrue(fragment.findPreference("manage_device_admin").isVisible());
        assertTrue(fragment.findPreference("enterprise_privacy").isVisible());
    }
}
