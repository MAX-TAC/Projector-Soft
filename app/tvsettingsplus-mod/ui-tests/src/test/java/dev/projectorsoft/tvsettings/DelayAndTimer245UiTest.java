package dev.projectorsoft.tvsettings;

import android.app.Activity;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import androidx.fragment.app.FragmentActivity;
import androidx.leanback.preference.LeanbackPreferenceFragmentCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33,qualifiers="w960dp-h540dp-land-television-xhdpi")
public class DelayAndTimer245UiTest {
    static final class Audio implements SoundDelayState.Backend {
        int saved=130,applied=13,writes;boolean reject;
        public SoundDelayState.Snapshot read(){return new SoundDelayState.Snapshot(10,30,String.valueOf(saved),applied,"speakers/profile1");}
        public boolean writeProvider(int value){writes++;if(reject)return false;saved=value;applied=value/10;return true;}
    }
    public static final class Host extends FragmentActivity {
        @Override public void onCreate(Bundle state){setTheme(androidx.leanback.R.style.Theme_Leanback);super.onCreate(state);NativeOverlayWindow.apply(this);if(state==null)getSupportFragmentManager().beginTransaction().add(android.R.id.content,new Page()).commitNow();}
    }
    public static final class Page extends LeanbackPreferenceFragmentCompat {
        final Audio audio=new Audio();
        @Override public void onCreatePreferences(Bundle state,String key){
            PreferenceScreen screen=getPreferenceManager().createPreferenceScreen(requireContext());screen.setTitle("Звук");setPreferenceScreen(screen);
            try {new OemSoundDelayPanel().addControl(requireContext(),screen,Preference.class,"sound_spdif_delay","Задержка цифрового выхода (S/PDIF)",10,audio);}
            catch(Exception e){throw new AssertionError(e);}
        }
    }
    private static void settle(Activity activity){
        for(int i=0;i<3;i++) {
            shadowOf(Looper.getMainLooper()).idle();View decor=activity.getWindow().getDecorView();
            decor.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY));decor.layout(0,0,1920,1080);
            decor.getViewTreeObserver().dispatchOnGlobalLayout();decor.getViewTreeObserver().dispatchOnPreDraw();
        }
    }
    private void assertReadout(Host host,Page page,String expected) {
        settle(host);View row=page.getListView().getChildAt(0);assertNotNull(row);
        TextView value=row.findViewById(NativeCardTheme.resourceId(host,"seekbar_value"));SeekBar seek=row.findViewById(NativeCardTheme.resourceId(host,"seekbar"));
        assertEquals(expected,value.getText());assertEquals(View.VISIBLE,value.getVisibility());assertSame(seek.getParent(),value.getParent());
        LinearLayout strip=(LinearLayout)seek.getParent();assertTrue(strip.indexOfChild(value)<strip.indexOfChild(seek));
        assertEquals(value.getTop()+value.getHeight()/2,seek.getTop()+seek.getHeight()/2,2);
        assertEquals(View.GONE,row.findViewById(android.R.id.summary).getVisibility());
        NativeSoundDelayPreference preference=page.findPreference("projectorsoft_sound_spdif_delay");assertNull(preference.getSummary());
        preference.onBindViewHolder((PreferenceViewHolder)page.getListView().getChildViewHolder(row));assertEquals(expected,value.getText());
    }
    @Test public void actualDelayAdapterShowsOnlyMillisecondsBeforeSliderAndKeepsUnitConversion() {
        org.robolectric.shadows.ShadowSystemProperties.override("ro.rjpj.machine.id","8054");
        Host host=Robolectric.buildActivity(Host.class).setup().visible().get();
        try {
            Page page=(Page)host.getSupportFragmentManager().findFragmentById(android.R.id.content);
            assertReadout(host,page,"130 мс");assertEquals(0,page.audio.writes);
            NativeSoundDelayPreference row=page.findPreference("projectorsoft_sound_spdif_delay");assertEquals(3,row.getValue());
            assertFalse(row.callChangeListener(4));assertEquals(140,page.audio.saved);assertReadout(host,page,"140 мс");assertEquals(1,page.audio.writes);
        } finally {host.finish();}
    }
    @Test public void rejectedDelayChangeRetainsActualReadoutAndReportsFailure() {
        org.robolectric.shadows.ShadowSystemProperties.override("ro.rjpj.machine.id","8054");
        Host host=Robolectric.buildActivity(Host.class).setup().visible().get();
        try {
            Page page=(Page)host.getSupportFragmentManager().findFragmentById(android.R.id.content);page.audio.reject=true;
            NativeSoundDelayPreference row=page.findPreference("projectorsoft_sound_spdif_delay");assertFalse(row.callChangeListener(4));settle(host);
            TextView value=page.getListView().getChildAt(0).findViewById(NativeCardTheme.resourceId(host,"seekbar_value"));assertEquals("130 мс",value.getText());
            assertEquals("Изменение не подтверждено",row.getSummary());assertEquals(130,page.audio.saved);
        } finally {host.finish();}
    }
    @Test public void ordinarySystemMenuExposesExistingProbePageWithoutStartingIt() {
        org.robolectric.shadows.ShadowSystemProperties.override("ro.rjpj.machine.id","8054");
        SystemSettingsActivity host=Robolectric.buildActivity(SystemSettingsActivity.class).setup().get();
        NativeSections.System page=(NativeSections.System)host.getSupportFragmentManager().findFragmentById(android.R.id.content);
        Preference route=page.findPreference("projectorsoft_page_HARDWARE");assertNotNull(route);assertEquals(NativeSections.Hardware.class.getName(),route.getFragment());
        assertNull(route.getOnPreferenceClickListener());assertNull(shadowOf(host).getNextStartedService());
        NativeSections.Hardware probe=new NativeSections.Hardware();host.getSupportFragmentManager().beginTransaction().replace(android.R.id.content,probe).commitNow();
        assertNotNull(probe.findPreference(HiddenPictureProbeUi.ROW));assertNull(shadowOf(host).getNextStartedService());host.finish();
    }
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void capturePhysicalMillisecondsLayout() throws Exception {
        org.robolectric.shadows.ShadowSystemProperties.override("ro.rjpj.machine.id","8054");
        Host host=Robolectric.buildActivity(Host.class).setup().visible().get();
        try {
            Page page=(Page)host.getSupportFragmentManager().findFragmentById(android.R.id.content);assertReadout(host,page,"130 мс");
            android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(1920,1080,android.graphics.Bitmap.Config.ARGB_8888);
            host.getWindow().getDecorView().draw(new android.graphics.Canvas(bitmap));
            java.io.File file=new java.io.File("build/ui-evidence/delay-245.png");file.getParentFile().mkdirs();
            try(java.io.FileOutputStream out=new java.io.FileOutputStream(file)){assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out));}finally{bitmap.recycle();}
        }finally{host.finish();}
    }
}
