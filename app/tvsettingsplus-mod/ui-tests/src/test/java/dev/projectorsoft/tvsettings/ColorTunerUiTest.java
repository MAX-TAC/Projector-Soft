package dev.projectorsoft.tvsettings;

import android.content.Context;
import android.os.Looper;
import android.provider.Settings;
import android.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceScreen;
import androidx.preference.SeekBarPreference;
import androidx.preference.SwitchPreference;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.robolectric.Shadows.shadowOf;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33,shadows=FunctionalRepairsUiTest.SerializedGlobal.class)
public class ColorTunerUiTest {
    @Before public void setup(){org.robolectric.shadows.ShadowSystemProperties.override("ro.rjpj.machine.id","8054");}
    private PreferenceScreen screen(Context context){return new PreferenceManager(context).createPreferenceScreen(context);}
    @Test public void exact21NativeSlidersHaveStepOneActualValuesAndNoAutomaticWrites() {
        Context context=RuntimeEnvironment.getApplication();PreferenceScreen screen=screen(context);
        ColorTunerStateTest.Device d=new ColorTunerStateTest.Device();new NativeColorTunerPanel(context,screen,d);
        assertEquals(0,d.writes);
        for(String key:ColorTunerState.KEYS){SeekBarPreference row=screen.findPreference(key);assertNotNull(row);assertEquals(0,row.getMin());assertEquals(100,row.getMax());assertEquals(1,row.getSeekBarIncrement());assertEquals(61,row.getValue());assertFalse(row.isPersistent());}
        assertTrue(screen.findPreference(ColorTunerState.ENABLE) instanceof SwitchPreference);
        for(String color:ColorTunerState.COLORS)assertTrue(screen.findPreference("color_tuner_"+color) instanceof PreferenceCategory);
        assertNull(screen.findPreference("tv_picture_color_tune_gain_red"));assertNull(screen.findPreference("tv_picture_color_tune_offset_blue"));
    }
    @Test public void productionGlobalAdapterPersistsSelectionAndReentryReadsItWithoutDefaults() {
        Context context=RuntimeEnvironment.getApplication();
        Settings.Global.putString(context.getContentResolver(),PicturePanelState.MODE,"16");Settings.Global.putString(context.getContentResolver(),PicturePanelState.TEMPERATURE,"0");Settings.Global.putString(context.getContentResolver(),PicturePanelState.HDR,"1");
        PreferenceScreen screen=screen(context);NativeColorTunerPanel.Provider provider=new NativeColorTunerPanel.Provider(context,()->"AndroidVideo");
        new NativeColorTunerPanel(context,screen,provider);String key="tv_picture_color_tune_hue_cvan";
        assertNull(provider.read(key));SeekBarPreference row=screen.findPreference(key);assertEquals(50,row.getValue());
        assertFalse(row.callChangeListener(53));assertEquals("53",provider.read(key));assertEquals(53,row.getValue());
        PreferenceScreen reopened=screen(context);new NativeColorTunerPanel(context,reopened,provider);assertEquals(53,((SeekBarPreference)reopened.findPreference(key)).getValue());
        assertNull(provider.read("tv_picture_color_tune_gain_red"));
    }
    @Test public void masterOffOnOffAndExternalValueReadbackTakePriorityOverLocalToggle() {
        Context context=RuntimeEnvironment.getApplication();PreferenceScreen screen=screen(context);ColorTunerStateTest.Device d=new ColorTunerStateTest.Device();
        NativeColorTunerPanel panel=new NativeColorTunerPanel(context,screen,d);SwitchPreference master=screen.findPreference(ColorTunerState.ENABLE);
        for(boolean wanted:new boolean[]{false,true,false}){assertFalse(master.callChangeListener(wanted));assertEquals(wanted,master.isChecked());}
        String key=ColorTunerState.KEYS.get(0);SeekBarPreference row=screen.findPreference(key);d.values.put(key,"72");
        int writes=d.writes;row.callChangeListener(65);assertEquals(writes,d.writes);assertEquals(72,row.getValue());
        d.values.put(key,"73");panel.refresh();assertEquals(73,row.getValue());
    }
    @Test public void failedProviderWriteShowsActualValueAndDoesNotMoveSliderFalsely() {
        Context context=RuntimeEnvironment.getApplication();PreferenceScreen screen=screen(context);ColorTunerStateTest.Device d=new ColorTunerStateTest.Device();d.failAt=1;
        new NativeColorTunerPanel(context,screen,d);SeekBarPreference row=screen.findPreference(ColorTunerState.KEYS.get(0));row.callChangeListener(75);assertEquals(61,row.getValue());
    }
    @Test public void resetRequiresConfirmationAndChangedContextDuringDialogStopsAllWrites() {
        OemScreens243UiTest.Host context=Robolectric.buildActivity(OemScreens243UiTest.Host.class).setup().get();
        ColorTunerStateTest.Device d=new ColorTunerStateTest.Device();PreferenceScreen screen=screen(context);new NativeColorTunerPanel(context,screen,d);
        screen.findPreference("color_tuner_reset").getOnPreferenceClickListener().onPreferenceClick(screen.findPreference("color_tuner_reset"));
        assertEquals(0,d.writes);d.context="HDMI1|16/0/1";
        AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();shadowOf(Looper.getMainLooper()).idle();assertEquals(0,d.writes);
    }
    @Test public void partialResetShowsReadbackAndCancelNeverWrites() {
        OemScreens243UiTest.Host context=Robolectric.buildActivity(OemScreens243UiTest.Host.class).setup().get();
        ColorTunerStateTest.Device d=new ColorTunerStateTest.Device();PreferenceScreen screen=screen(context);
        NativeColorTunerPanel panel=new NativeColorTunerPanel(context,screen,d);
        panel.confirmReset();ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();shadowOf(Looper.getMainLooper()).idle();assertEquals(0,d.writes);
        d.failAt=2;panel.confirmReset();ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();shadowOf(Looper.getMainLooper()).idle();
        assertEquals(2,d.writes);assertEquals(50,((SeekBarPreference)screen.findPreference(ColorTunerState.KEYS.get(0))).getValue());
        assertEquals(61,((SeekBarPreference)screen.findPreference(ColorTunerState.KEYS.get(1))).getValue());
        assertTrue(org.robolectric.shadows.ShadowToast.getTextOfLatestToast().contains("частично"));
    }
    @Test public void pageIsInsideOriginalPictureColorGroupAndSurvivesLifecycle() {
        PictureSettingsActivity activity=Robolectric.buildActivity(PictureSettingsActivity.class).setup().get();
        NativeSections.Picture page=(NativeSections.Picture)activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        PreferenceCategory group=page.findPreference("projectorsoft_picture_group_color");Preference row=group.findPreference("projectorsoft_page_COLOR_TUNER");
        assertEquals(NativeSections.ColorTuner.class.getName(),row.getFragment());assertNull(row.getOnPreferenceClickListener());
        org.robolectric.android.controller.ActivityController<ColorTunerSettingsActivity> lifecycle=Robolectric.buildActivity(ColorTunerSettingsActivity.class).setup();
        NativeSections.ColorTuner color=(NativeSections.ColorTuner)lifecycle.get().getSupportFragmentManager().findFragmentById(android.R.id.content);
        assertEquals("Цветокоррекция",color.getPreferenceScreen().getTitle());assertNotNull(color.findPreference(ColorTunerState.KEYS.get(20)));
        lifecycle.pause().stop().start().resume();assertNotNull(color.findPreference(ColorTunerState.ENABLE));lifecycle.pause().stop().destroy();
    }
}
