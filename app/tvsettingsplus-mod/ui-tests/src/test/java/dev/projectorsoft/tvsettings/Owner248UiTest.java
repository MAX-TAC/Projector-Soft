package dev.projectorsoft.tvsettings;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Looper;
import android.provider.Settings;
import android.transition.Scene;
import android.transition.Slide;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceScreen;
import androidx.preference.SeekBarPreference;
import androidx.preference.SwitchPreference;
import com.android.tv.settings.MainFragment;
import com.android.tv.settings.MainSettings;
import com.android.tv.settings.device.display.daydream.DaydreamFragment;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.RobolectricTestRunner;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33,qualifiers="w960dp-h540dp-land-television-xhdpi")
public class Owner248UiTest {
    private void settle(Activity a){
        for(int i=0;i<3;i++) {
            View decor=a.getWindow().getDecorView();
            decor.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY));
            decor.layout(0,0,1920,1080);decor.getViewTreeObserver().dispatchOnGlobalLayout();
            shadowOf(Looper.getMainLooper()).idleFor(300,TimeUnit.MILLISECONDS);
        }
    }
    private View content(Activity a){return a.findViewById(android.R.id.content);}

    @Test public void fullScreenActivityHidesOldCardAndBackRestoresSameNavigator(){
        ActivityController<CardThemeUiTest.StockPaneActivity> menu=Robolectric.buildActivity(CardThemeUiTest.StockPaneActivity.class).setup().visible();
        settle(menu.get());Fragment original=menu.get().getSupportFragmentManager().findFragmentById(android.R.id.content);
        menu.pause();
        ActivityController<Activity> editor=Robolectric.buildActivity(Activity.class).setup().visible();
        assertEquals(0f,content(menu.get()).getAlpha(),0f);
        assertEquals(1f,content(editor.get()).getAlpha(),0f);
        editor.pause().stop().destroy();menu.resume();settle(menu.get());
        assertEquals(1f,content(menu.get()).getAlpha(),0f);
        assertSame(original,menu.get().getSupportFragmentManager().findFragmentById(android.R.id.content));
        menu.pause().stop().destroy();
    }
    @Test public void dismissingSliderWhileAnotherActivityIsOpenDoesNotReshowUnderlyingCard(){
        ActivityController<CardThemeUiTest.StockPaneActivity> menu=Robolectric.buildActivity(CardThemeUiTest.StockPaneActivity.class).setup().visible();settle(menu.get());
        Dialog dialog=new Dialog(menu.get());
        NativeOverlayWindow.MenuSuspension cover=NativeOverlayWindow.hideMenusForDialog(menu.get(),dialog,null);
        menu.pause();ActivityController<Activity> full=Robolectric.buildActivity(Activity.class).setup();
        cover.close();assertEquals(0f,content(menu.get()).getAlpha(),0f);
        full.pause().stop().destroy();menu.resume();assertEquals(1f,content(menu.get()).getAlpha(),0f);
        menu.pause().stop().destroy();
    }
    @Test public void sceneKeepsOriginalCommitActionExactlyOnceWithoutSecondSlide(){
        Activity a=Robolectric.buildActivity(Activity.class).setup().get();FrameLayout root=new FrameLayout(a);
        AtomicInteger calls=new AtomicInteger();Scene scene=new Scene(root);scene.setEnterAction(calls::incrementAndGet);
        NativeOverlayWindow.enterScene(scene,new Slide(android.view.Gravity.BOTTOM));assertEquals(1,calls.get());
        assertEquals(0f,root.getTranslationY(),0f);assertEquals(1f,root.getScaleX(),0f);
    }
    @Test public void siblingGuidedEditorHidesPaneAndRestoresItEvenWithoutPreferenceResume(){
        CardThemeUiTest.StockPaneActivity a=Robolectric.buildActivity(CardThemeUiTest.StockPaneActivity.class).setup().visible().get();settle(a);
        View pane=a.findViewById(NativeCardTheme.resourceId(a,"settings_preference_fragment_container"));
        FrameLayout editors=new FrameLayout(a);editors.setId(0x7e0d0820);((ViewGroup)content(a)).addView(editors,new ViewGroup.LayoutParams(-1,-1));
        androidx.leanback.app.GuidedStepSupportFragment editor=new androidx.leanback.app.GuidedStepSupportFragment();
        a.getSupportFragmentManager().beginTransaction().add(editors.getId(),editor).commitNow();
        assertEquals(View.INVISIBLE,pane.getVisibility());assertEquals(View.VISIBLE,editor.getView().getVisibility());
        a.getSupportFragmentManager().beginTransaction().remove(editor).commitNow();
        assertEquals(View.VISIBLE,pane.getVisibility());
    }
    @Test public void allPreferencePagesUseWholeRootHorizontal190msTransitions(){
        for(Fragment page:new Fragment[]{new NativeSections.System(),new NativeSections.Power(),new DaydreamFragment(),new NativeSections.ColorTuner()}) {
            FrameLayout view=new FrameLayout(RuntimeEnvironment.getApplication());NativePictureTransitions.prepare(page,view);
            assertTrue(view.isTransitionGroup());Slide transition=(Slide)page.getEnterTransition();
            assertEquals(android.view.Gravity.END,transition.getSlideEdge());assertEquals(190,transition.getDuration());
            assertEquals(java.util.List.of(view),transition.getTargets());assertEquals(0f,view.getTranslationY(),0f);
        }
    }
    @Test public void nestedPreferenceFramesHaveOneOpaqueSurfaceAndOneShadow(){
        CardThemeUiTest.StockPaneActivity a=Robolectric.buildActivity(CardThemeUiTest.StockPaneActivity.class).setup().visible().get();settle(a);
        ViewGroup host=a.findViewById(NativeCardTheme.resourceId(a,"settings_preference_fragment_container"));
        View frame=host.findViewById(NativeCardTheme.resourceId(a,"main_frame"));
        assertTrue(host.getElevation()>0);assertEquals(0f,frame.getElevation(),0f);
        assertEquals(Color.TRANSPARENT,((ColorDrawable)frame.getBackground()).getColor());
        Object surface=host.getBackground();NativeCardTheme.scan(content(a),NativeCardTheme.palette(a));assertSame(surface,host.getBackground());
    }
    @Test public void wifiGlyphDoesNotShareMutableStockNetworkDrawable(){
        MainSettings a=Robolectric.buildActivity(MainSettings.class).setup().get();MainFragment fragment=(MainFragment)a.getSupportFragmentManager().findFragmentById(android.R.id.content);
        Preference original=fragment.findPreference("network"),wifi=fragment.findPreference("projectorsoft_root_NETWORK");
        assertNotNull(wifi.getIcon());assertNotSame(original.getIcon(),wifi.getIcon());Object ours=wifi.getIcon();
        original.setIcon(new ColorDrawable(Color.BLACK));StockMainSettingsMenu.install(fragment);assertSame(ours,wifi.getIcon());
    }
    @Test public void colorTunerOffHidesAllSevenGroupsAndResetWithoutErasingValues(){
        android.content.Context c=RuntimeEnvironment.getApplication();PreferenceScreen s=new PreferenceManager(c).createPreferenceScreen(c);
        ColorTunerStateTest.Device device=new ColorTunerStateTest.Device();NativeColorTunerPanel panel=new NativeColorTunerPanel(c,s,device);
        SwitchPreference enable=s.findPreference(ColorTunerState.ENABLE);
        for(boolean on:new boolean[]{false,true,false}) {
            enable.getOnPreferenceChangeListener().onPreferenceChange(enable,on);
            for(String color:ColorTunerState.COLORS)assertEquals(on,s.findPreference("color_tuner_"+color).isVisible());
            assertEquals(on,s.findPreference("color_tuner_reset").isVisible());
            for(String key:ColorTunerState.KEYS)assertEquals("61",device.values.get(key));
        }
        device.values.put(ColorTunerState.ENABLE,"1");panel.refresh();assertTrue(s.findPreference("color_tuner_red").isVisible());
        int writes=device.writes;new NativeColorTunerPanel(c,new PreferenceManager(c).createPreferenceScreen(c),device);assertEquals(writes,device.writes);
    }
    @Test public void screensaverUsesStockFragmentAndUserChoiceSurvivesLegacyPolicy(){
        ActivityController<ScreensaverSettingsActivity> lifecycle=Robolectric.buildActivity(ScreensaverSettingsActivity.class).setup();
        ScreensaverSettingsActivity a=lifecycle.get();DaydreamFragment f=(DaydreamFragment)a.getSupportFragmentManager().findFragmentById(android.R.id.content);
        NativeOemScreens.update(f);NativeOemScreens.update(f);Preference row=f.findPreference("dreamTime");
        assertEquals("Заставка",f.getPreferenceScreen().getTitle());assertEquals(0,f.callbacks);
        Settings.System.putInt(a.getContentResolver(),"screen_off_timeout",300000);Settings.Secure.putInt(a.getContentResolver(),"screensaver_enabled",1);
        f.accept=false;assertFalse(row.callChangeListener("300000"));
        assertFalse(a.getSharedPreferences("projectorsoft_presentation",0).getBoolean("user_screensaver",false));
        f.accept=true;row.getOnPreferenceChangeListener().onPreferenceChange(row,"300000");assertEquals(2,f.callbacks);
        OemScreenTimeoutSafetyHook.ensureNever(a);
        assertEquals(300000,Settings.System.getInt(a.getContentResolver(),"screen_off_timeout",0));
        assertEquals(1,Settings.Secure.getInt(a.getContentResolver(),"screensaver_enabled",0));
        assertFalse("Legacy status must not call an enabled Dream disabled",OemScreenTimeoutSafetyHook.allDisabled(a));
        lifecycle.pause().stop().destroy();
    }
    @Test public void soundSwitchesHaveNoExplanatorySummariesAndFrameRateRouteIsInPicture(){
        SoundSettingsActivity a=Robolectric.buildActivity(SoundSettingsActivity.class).setup().get();
        NativeSections.Sound sound=(NativeSections.Sound)a.getSupportFragmentManager().findFragmentById(android.R.id.content);
        for(String key:new String[]{"projectorsoft_arc_enabled",NativeEarcPreference.UI_KEY,"projectorsoft_key_tone"}) {
            Preference row=sound.findPreference(key);if(row!=null)assertNull(row.getSummary());
        }
        PictureSettingsActivity p=Robolectric.buildActivity(PictureSettingsActivity.class).setup().get();
        NativeSections.Picture picture=(NativeSections.Picture)p.getSupportFragmentManager().findFragmentById(android.R.id.content);
        Preference rate=picture.findPreference("match_content_frame_rate");assertNotNull(rate);
        assertEquals("com.android.tv.settings.device.displaysound.MatchContentFrameRateFragment",rate.getFragment());assertNull(rate.getOnPreferenceClickListener());
        ProjectorPowerSettingsActivity power=Robolectric.buildActivity(ProjectorPowerSettingsActivity.class).setup().get();
        NativeSections.Power page=(NativeSections.Power)power.getSupportFragmentManager().findFragmentById(android.R.id.content);
        assertEquals("com.android.tv.settings.partnercustomizer.power.PowerFragment",page.findPreference("shutdown_timers").getFragment());
    }
}
