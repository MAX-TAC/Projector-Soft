package dev.projectorsoft.tvsettings;

import android.content.ContentResolver;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreference;
import androidx.recyclerview.widget.RecyclerView;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33, qualifiers="w960dp-h540dp-land-television-xhdpi", shadows=LiveToneUiTest.Provider.class)
public class LiveToneUiTest {
    @Implements(Settings.Global.class)
    public static class Provider extends FunctionalRepairsUiTest.SerializedGlobal {
        static String mode;
        static int writes;
        @Implementation protected static boolean putInt(ContentResolver resolver, String key, int value) {
            if (!ProjectorExtras.LIVE_TONE.equals(key))
                return Settings.Global.putString(resolver, key, String.valueOf(value));
            writes++;
            if ("reject".equals(mode)) return false;
            if ("ignore".equals(mode)) return true;
            if ("throw".equals(mode)) throw new SecurityException("provider refused");
            boolean accepted = Settings.Global.putString(resolver, key, String.valueOf(value));
            return !"partial".equals(mode) && accepted;
        }
    }
    @Before public void reset() { Provider.mode="normal"; Provider.writes=0; }
    private ContentResolver resolver() { return RuntimeEnvironment.getApplication().getContentResolver(); }
    private SwitchPreference install(PreferenceScreen screen) {
        ProjectorExtras.installPicture(screen.getContext(), screen);
        return screen.findPreference(ProjectorExtras.KEY_LIVE_TONE);
    }
    private PreferenceScreen screen() {
        return new PreferenceManager(RuntimeEnvironment.getApplication())
                .createPreferenceScreen(RuntimeEnvironment.getApplication());
    }

    @Test public void actualClicksSupportOffOnOffAndReentryDoesNotApplyAnotherValue() {
        Settings.Global.putString(resolver(), ProjectorExtras.LIVE_TONE, "0");
        CardThemeUiTest.MenuActivity activity = Robolectric.buildActivity(CardThemeUiTest.MenuActivity.class)
                .setup().visible().get();
        try {
            CardThemeUiTest.Menu page = (CardThemeUiTest.Menu) activity.getSupportFragmentManager()
                    .findFragmentById(android.R.id.content);
            SwitchPreference toggle = install(page.getPreferenceScreen());
            assertEquals(0, Provider.writes);
            for (boolean wanted : new boolean[]{true, false}) {
                for (int pass=0; pass<2; pass++) {
                    shadowOf(Looper.getMainLooper()).idle();
                    View decor=activity.getWindow().getDecorView();
                    decor.measure(View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY));
                    decor.layout(0,0,1920,1080);
                }
                View row=null;
                RecyclerView list=page.getListView();
                for (int i=0;i<list.getChildCount();i++) {
                    TextView title=list.getChildAt(i).findViewById(android.R.id.title);
                    if (title!=null && toggle.getTitle().toString().contentEquals(title.getText()))
                        row=list.getChildAt(i);
                }
                assertNotNull(row);
                assertTrue(row.performClick());
                shadowOf(Looper.getMainLooper()).idle();
                assertEquals(wanted, toggle.isChecked());
                assertEquals(wanted ? "1" : "0", Settings.Global.getString(resolver(), ProjectorExtras.LIVE_TONE));
            }
            assertEquals(2, Provider.writes);
        } finally { activity.finish(); }
        SwitchPreference reopened=install(screen());
        assertFalse(reopened.isChecked());
        assertEquals(2, Provider.writes);
        Settings.Global.putString(resolver(), ProjectorExtras.LIVE_TONE, "1");
        assertTrue(install(screen()).isChecked());
        assertEquals(2, Provider.writes);
    }

    @Test public void invalidAndStaleRequestsDoNotOverwriteExternalChanges() {
        Settings.Global.putString(resolver(), ProjectorExtras.LIVE_TONE, "0");
        PreferenceScreen screen=screen();
        SwitchPreference toggle=install(screen);
        for (Object invalid : new Object[]{null,"1",1}) assertFalse(toggle.callChangeListener(invalid));
        assertEquals(0,Provider.writes);
        Settings.Global.putString(resolver(), ProjectorExtras.LIVE_TONE, "1");
        assertFalse(toggle.callChangeListener(false));
        assertTrue(toggle.isChecked());
        assertEquals("1",Settings.Global.getString(resolver(),ProjectorExtras.LIVE_TONE));
        assertEquals(0,Provider.writes);
        assertFalse(toggle.callChangeListener(false));
        assertFalse(toggle.isChecked());
        assertEquals("0",Settings.Global.getString(resolver(),ProjectorExtras.LIVE_TONE));
        assertEquals(1,Provider.writes);
        Settings.Global.putString(resolver(), ProjectorExtras.LIVE_TONE, "1");
        ProjectorExtras.refresh(screen.getContext(),screen);
        assertTrue(toggle.isChecked());
        assertEquals(1,Provider.writes);
    }

    @Test public void providerFailureAndMismatchedReadbackShowTheActualStateWithoutReplay() {
        for (String mode : new String[]{"reject","ignore","throw","partial"}) {
            Provider.mode=mode;
            Provider.writes=0;
            Settings.Global.putString(resolver(), ProjectorExtras.LIVE_TONE, "0");
            SwitchPreference toggle=install(screen());
            assertFalse(toggle.callChangeListener(true));
            assertEquals("partial".equals(mode), toggle.isChecked());
            assertEquals("partial".equals(mode) ? "1" : "0",
                    Settings.Global.getString(resolver(),ProjectorExtras.LIVE_TONE));
            assertEquals(1,Provider.writes);
        }
    }
}
