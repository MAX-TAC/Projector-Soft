package dev.projectorsoft.tvsettings;

import android.app.Activity;
import android.os.Bundle;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.SeekBar;
import android.widget.TextView;
import androidx.fragment.app.FragmentActivity;
import androidx.leanback.preference.LeanbackListPreferenceDialogFragmentCompat;
import androidx.leanback.preference.LeanbackPreferenceFragmentCompat;
import androidx.preference.ListPreference;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;
import androidx.recyclerview.widget.RecyclerView;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33, qualifiers="en-rUS-w960dp-h540dp-land-television-xhdpi")
public class PickerAndEqualizerUiTest {
    private Host activity;
    private static final String[] TITLES = {"Источник при включении", "Совместимость HDMI (EDID)",
            "Яркость источника света", "Размер текста"};

    public static final class Host extends FragmentActivity {
        @Override public void onCreate(Bundle state) {
            setTheme(androidx.leanback.R.style.Theme_Leanback);
            super.onCreate(state);
            NativeOverlayWindow.apply(this);
            if (state == null) getSupportFragmentManager().beginTransaction()
                    .replace(android.R.id.content, new Page()).commitNow();
        }
    }

    public static final class Page extends LeanbackPreferenceFragmentCompat {
        int changes;
        BtEqualizerPanel.BandPreference band;
        @Override public void onCreatePreferences(Bundle state, String key) {
            PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(requireContext());
            screen.setTitle("Настройки");
            setPreferenceScreen(screen);
            for (int i = 0; i < TITLES.length; i++) {
                ListPreference row = new ListPreference(requireContext());
                row.setKey("picker_" + i);
                row.setTitle(TITLES[i]); // Same programmatic construction as production controls.
                row.setEntries(new String[]{"Первый", "Второй"});
                row.setEntryValues(new String[]{"0", "1"});
                row.setPersistent(false);
                row.setValue("0");
                row.setOnPreferenceChangeListener((pref, value) -> { changes++; return false; });
                screen.addPreference(row);
            }
            band = new BtEqualizerPanel.BandPreference(requireContext());
            band.setKey("band");
            band.setTitle("1 000 Гц");
            band.setPersistent(false);
            band.setMin(-1500);
            band.setMax(1500);
            band.setSeekBarIncrement(100);
            band.setValue(300);
            screen.addPreference(band);
        }
    }

    private void start() {
        activity = Robolectric.buildActivity(Host.class).setup().visible().get();
        settle(activity);
    }
    private Page page() {
        return (Page) activity.getSupportFragmentManager().getFragments().get(0);
    }
    private static void settle(Activity activity) {
        for (int i = 0; i < 3; i++) {
            shadowOf(Looper.getMainLooper()).idleFor(300, TimeUnit.MILLISECONDS);
            View decor = activity.getWindow().getDecorView();
            decor.measure(View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY));
            decor.layout(0, 0, 1920, 1080);
            decor.getViewTreeObserver().dispatchOnGlobalLayout();
            decor.getViewTreeObserver().dispatchOnPreDraw();
        }
    }
    private LeanbackListPreferenceDialogFragmentCompat open(int index) {
        LeanbackListPreferenceDialogFragmentCompat picker =
                LeanbackListPreferenceDialogFragmentCompat.newInstanceSingle("picker_" + index);
        picker.setTargetFragment(page(), 0);
        activity.getSupportFragmentManager().beginTransaction()
                .add(android.R.id.content, picker).addToBackStack("picker").commit();
        activity.getSupportFragmentManager().executePendingTransactions();
        settle(activity);
        return picker;
    }
    private TextView heading(LeanbackListPreferenceDialogFragmentCompat picker) {
        return picker.requireView().findViewById(NativeCardTheme.resourceId(activity, "decor_title"));
    }
    @After public void cleanup() { if (activity != null) activity.finish(); }

    @Test public void programmaticPickersHaveVisibleCenteredNamesAndBackKeepsTheirValues() {
        start();
        Page page = page();
        for (int i = 0; i < TITLES.length; i++) {
            LeanbackListPreferenceDialogFragmentCompat picker = open(i);
            TextView title = heading(picker);
            assertEquals(TITLES[i], title.getText().toString());
            assertEquals(View.VISIBLE, title.getVisibility());
            assertEquals(Gravity.CENTER, title.getGravity());
            assertTrue(title.getWidth() > 0);
            assertTrue(activity.getSupportFragmentManager().popBackStackImmediate());
            settle(activity);
            assertEquals("0", ((ListPreference) page.findPreference("picker_" + i)).getValue());
        }
        assertEquals(0, page.changes);
    }

    @Test public void explicitDialogTitleIsPreservedAndSelectionStillCallsTheOriginalListener() {
        start();
        ListPreference row = page().findPreference("picker_0");
        row.setDialogTitle("Выберите источник");
        LeanbackListPreferenceDialogFragmentCompat picker = open(0);
        assertEquals("Выберите источник", heading(picker).getText());
        RecyclerView options = picker.requireView().findViewById(android.R.id.list);
        assertTrue(options.findViewHolderForAdapterPosition(1).itemView.performClick());
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, page().changes);
        assertEquals("0", row.getValue()); // Listener rejected the change, unchanged by styling.
    }

    @Test public void restoredEmptyHeadingUsesThePreferenceTitleWithoutChangingSelection() {
        start();
        LeanbackListPreferenceDialogFragmentCompat picker = open(2);
        heading(picker).setText("");
        NativeOverlayWindow.restoreDialogHeading(picker, picker.requireView());
        assertEquals(TITLES[2], heading(picker).getText());
        assertEquals(0, page().changes);
        assertEquals("0", ((ListPreference) page().findPreference("picker_2")).getValue());
    }

    @Test public void classicPreferenceDialogAlsoHasItsNameAndCenteredHeading() {
        start();
        // AppCompat alerts need AppCompat's dialog layout attributes; the TV-only
        // Leanback host used by the other tests deliberately does not provide them.
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat);
        androidx.preference.ListPreferenceDialogFragmentCompat dialog =
                androidx.preference.ListPreferenceDialogFragmentCompat.newInstance("picker_1");
        dialog.setTargetFragment(page(), 0);
        dialog.show(activity.getSupportFragmentManager(), "classic");
        activity.getSupportFragmentManager().executePendingTransactions();
        settle(activity);
        int id = NativeCardTheme.resourceId(activity, "alertTitle");
        if (id == 0) id = activity.getResources().getIdentifier("alertTitle", "id", "android");
        TextView title = dialog.requireDialog().getWindow().getDecorView().findViewById(id);
        assertNotNull(title);
        assertEquals(TITLES[1], title.getText());
        assertEquals(Gravity.CENTER, title.getGravity());
        dialog.requireDialog().cancel();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(0, page().changes);
        assertEquals("0", ((ListPreference) page().findPreference("picker_1")).getValue());
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void renderPickerAndFormattedGainFromRealViews() throws Exception {
        start();
        saveImage("eq");
        open(0);
        saveImage("boot-source");
    }

    private void saveImage(String name) throws Exception {
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(1920, 1080,
                android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
        canvas.drawColor(android.graphics.Color.rgb(20, 25, 30));
        activity.getWindow().getDecorView().draw(canvas);
        java.io.File file = new java.io.File("build/ui-evidence/cards-238-" + name + ".png");
        file.getParentFile().mkdirs();
        try (java.io.FileOutputStream stream = new java.io.FileOutputStream(file)) {
            assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream));
        } finally { bitmap.recycle(); }
    }

    private View bandRow() {
        RecyclerView list = page().getListView();
        for (int i = 0; i < list.getChildCount(); i++) {
            View view = list.getChildAt(i);
            TextView title = view.findViewById(android.R.id.title);
            if (title != null && "1 000 Гц".contentEquals(title.getText())) return view;
        }
        throw new AssertionError("Band row missing");
    }

    @Test public void gainAppearsOnceInDecibelsOnTheSliderLineAndSurvivesRebinding() {
        start();
        for (int level : new int[]{300, -600, 0, 1500}) {
            page().band.setValue(level);
            settle(activity);
            View row = bandRow();
            TextView value = row.findViewById(NativeCardTheme.resourceId(activity, "seekbar_value"));
            SeekBar slider = row.findViewById(NativeCardTheme.resourceId(activity, "seekbar"));
            assertEquals(String.format(java.util.Locale.US, "%+.1f дБ", level / 100f), value.getText());
            assertEquals(View.VISIBLE, value.getVisibility());
            assertSame(slider.getParent(), value.getParent());
            TextView summary = row.findViewById(android.R.id.summary);
            assertEquals(View.GONE, summary.getVisibility());
            assertEquals(level, page().band.getValue());
            page().band.onBindViewHolder((PreferenceViewHolder) page().getListView().getChildViewHolder(row));
            assertTrue(value.getText().toString().endsWith("дБ"));
        }
        assertEquals(0, page().changes);
    }
}
