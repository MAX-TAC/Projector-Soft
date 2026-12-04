package dev.projectorsoft.tvsettings;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceGroup;
import androidx.recyclerview.widget.RecyclerView;
import com.android.tv.settings.MainSettings;
import com.android.tv.settings.SettingsPreferenceFragment;
import com.android.tv.settings.partnercustomizer.power.PowerFragment;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33,qualifiers="w960dp-h540dp-land-television-xhdpi")
public class Owner249UiTest {
    private void settle(Activity a){for(int i=0;i<3;i++){
        View v=a.getWindow().getDecorView();v.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY));
        v.layout(0,0,1920,1080);v.getViewTreeObserver().dispatchOnGlobalLayout();shadowOf(Looper.getMainLooper()).idleFor(300,java.util.concurrent.TimeUnit.MILLISECONDS);
    }}
    @Test public void pictureHelpOpensWithoutChangingProfilesAndIsAvailableOnAllColorPages(){
        PictureSettingsActivity a=Robolectric.buildActivity(PictureSettingsActivity.class).setup().get();
        NativeSections.Picture page=(NativeSections.Picture)a.getSupportFragmentManager().findFragmentById(android.R.id.content);
        Settings.Global.putString(a.getContentResolver(),"picture_mode","16");Settings.Global.putString(a.getContentResolver(),"picture_contrast","54");
        Preference help=page.findPreference(PictureStorageHelp.KEY);assertNotNull(help);help.performClick();
        AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();assertTrue(dialog.isShowing());
        String text=((TextView)dialog.findViewById(android.R.id.message)).getText().toString();
        assertTrue(text.contains("SDR и HDR"));assertTrue(text.contains("ОБЩАЯ НАСТРОЙКА ANDROID"));assertTrue(text.contains("ЕЩЁ УТОЧНЯЕТСЯ"));
        assertEquals("16",Settings.Global.getString(a.getContentResolver(),"picture_mode"));assertEquals("54",Settings.Global.getString(a.getContentResolver(),"picture_contrast"));dialog.dismiss();
        ColorTemperatureSettingsActivity color=Robolectric.buildActivity(ColorTemperatureSettingsActivity.class).setup().get();
        NativeSections.ColorTemperature temperature=(NativeSections.ColorTemperature)color.getSupportFragmentManager().findFragmentById(android.R.id.content);
        assertNotNull(temperature.findPreference(PictureStorageHelp.KEY));
        ColorTunerSettingsActivity tuner=Robolectric.buildActivity(ColorTunerSettingsActivity.class).setup().get();
        NativeSections.ColorTuner sectors=(NativeSections.ColorTuner)tuner.getSupportFragmentManager().findFragmentById(android.R.id.content);
        assertNotNull(sectors.findPreference("color_tuner_help").getOnPreferenceClickListener());
    }
    @Test public void contentFrameRateIsImmediatelyBelowMemcInProcessingWithoutASecondCopy(){
        PictureSettingsActivity a=Robolectric.buildActivity(PictureSettingsActivity.class).setup().get();
        NativeSections.Picture page=(NativeSections.Picture)a.getSupportFragmentManager().findFragmentById(android.R.id.content);
        PreferenceGroup group=page.findPreference("projectorsoft_picture_group_processing");
        int memc=-1,rate=-1;
        for(int i=0;i<group.getPreferenceCount();i++){String k=group.getPreference(i).getKey();if("match_content_frame_rate".equals(k))rate=i;if("projectorsoft_picture_read_tv_picture_advance_video_mjc_effect".equals(k))memc=i;}
        assertTrue(memc>=0);assertEquals(memc+1,rate);
        PreferenceGroup video=page.findPreference("projectorsoft_picture_group_video");assertNull(video.findPreference("match_content_frame_rate"));
    }
    @Test public void probeUiSdkServiceAndJournalCodeHaveBeenRemoved(){
        for(String name:new String[]{"HiddenPictureProbe","HiddenPictureProbeService","HiddenPictureProbeStore","HiddenPictureProbeUi","HiddenPictureOemBackend"}){
            try{Class.forName("dev.projectorsoft.tvsettings."+name);fail(name);}catch(ClassNotFoundException expected){}
        }
    }
    @Test public void mainMenuEnforcesOnlyIdleNeverAndKeepsDreamAndExplicitTimers(){
        android.content.Context c=org.robolectric.RuntimeEnvironment.getApplication();
        Settings.Secure.putInt(c.getContentResolver(),"attentive_timeout",14400000);
        Settings.Secure.putInt(c.getContentResolver(),"screensaver_enabled",1);Settings.System.putInt(c.getContentResolver(),"screen_off_timeout",300000);
        Settings.Global.putInt(c.getContentResolver(),"power_switch_off_timer",120);Settings.Global.putInt(c.getContentResolver(),"tv_timer_sleep_timer_entry_values",3);
        Robolectric.buildActivity(MainSettings.class).setup();
        assertEquals(-1,Settings.Secure.getInt(c.getContentResolver(),"attentive_timeout",0));
        assertEquals(1,Settings.Secure.getInt(c.getContentResolver(),"screensaver_enabled",0));assertEquals(300000,Settings.System.getInt(c.getContentResolver(),"screen_off_timeout",0));
        assertEquals(120,Settings.Global.getInt(c.getContentResolver(),"power_switch_off_timer",0));assertEquals(3,Settings.Global.getInt(c.getContentResolver(),"tv_timer_sleep_timer_entry_values",0));
    }
    @Test public void neverPolicyPrecedesOemPreferenceCreationAndAutoSleepIsNotVisible(){
        OemScreens243UiTest.Host a=Robolectric.buildActivity(OemScreens243UiTest.Host.class).setup().get();
        Settings.Secure.putInt(a.getContentResolver(),"attentive_timeout",21600000);
        PowerFragment power=new PowerFragment();a.getSupportFragmentManager().beginTransaction().add(android.R.id.content,power).commitNow();
        assertEquals("-1",power.timeoutAtCreation);assertFalse(power.findPreference("power_auto_sleep").isVisible());
        assertTrue(power.findPreference("power_sleep_timer").isVisible());assertTrue(power.findPreference("power_switch_off_timer").isVisible());
        power.findPreference("projectorsoft_timer_help").performClick();String text=((TextView)ShadowAlertDialog.getLatestAlertDialog().findViewById(android.R.id.message)).getText().toString();
        assertTrue(text.contains("Разовый"));assertTrue(text.contains("при включении экрана"));assertTrue(text.contains("полной перезагрузки"));
        assertEquals("-1",Settings.Secure.getString(a.getContentResolver(),"attentive_timeout"));
    }
    public static final class NetworkRows extends SettingsPreferenceFragment {
        Preference wifi,bluetooth;
        @Override public int getPageId(){return 0;}
        @Override public void onCreatePreferences(Bundle b,String key){
            PreferenceScreen s=getPreferenceManager().createPreferenceScreen(requireContext());s.setTitle("Сеть");setPreferenceScreen(s);
            wifi=new Preference(requireContext());wifi.setTitle("Домашняя сеть");wifi.setSummary("Подключено");
            wifi.setLayoutResource(dev.projectorsoft.tvsettings.R.layout.test_wifi_access_point);s.addPreference(wifi);
            bluetooth=new Preference(requireContext());bluetooth.setTitle("Саундбар");bluetooth.setSummary("Подключено");s.addPreference(bluetooth);
        }
    }
    @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void exactWifiTextPaddingMatchesBluetoothAndLongSsidStillWraps() throws Exception {
        OemScreens243UiTest.Host a=Robolectric.buildActivity(OemScreens243UiTest.Host.class).setup().visible().get();NetworkRows page=new NetworkRows();
        a.getSupportFragmentManager().beginTransaction().add(android.R.id.content,page).commitNow();settle(a);
        RecyclerView list=page.getListView();NativeCardTheme.list(list,NativeCardTheme.palette(a));settle(a);
        View wifi=list.findViewHolderForAdapterPosition(0).itemView,bt=list.findViewHolderForAdapterPosition(1).itemView;
        assertEquals(bt.getHeight(),wifi.getHeight());TextView title=wifi.findViewById(android.R.id.title);
        assertEquals(0,((View)title.getParent()).getPaddingTop());assertEquals(0,((View)title.getParent()).getPaddingBottom());
        page.wifi.setTitle("Очень длинное название домашней беспроводной сети для проверки переноса");settle(a);NativeCardTheme.list(list,NativeCardTheme.palette(a));settle(a);
        wifi=list.findViewHolderForAdapterPosition(0).itemView;title=wifi.findViewById(android.R.id.title);
        assertTrue(title.getLineCount()>1);assertTrue(wifi.getHeight()>bt.getHeight());
        page.wifi.setTitle("Домашняя сеть");settle(a);NativeCardTheme.list(list,NativeCardTheme.palette(a));settle(a);
        assertEquals(bt.getHeight(),list.findViewHolderForAdapterPosition(0).itemView.getHeight());
        android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(1920,1080,android.graphics.Bitmap.Config.ARGB_8888);
        a.getWindow().getDecorView().draw(new android.graphics.Canvas(image));
        java.io.File file=new java.io.File("build/ui-evidence/wifi-spacing-249.png");file.getParentFile().mkdirs();
        try(java.io.FileOutputStream out=new java.io.FileOutputStream(file)){assertTrue(image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out));}finally{image.recycle();}
    }
}
