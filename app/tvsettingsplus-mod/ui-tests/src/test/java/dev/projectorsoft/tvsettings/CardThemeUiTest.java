package dev.projectorsoft.tvsettings;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Bundle;
import android.os.Looper;
import android.provider.Settings;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.SeekBar;
import androidx.fragment.app.FragmentActivity;
import androidx.leanback.preference.LeanbackPreferenceFragmentCompat;
import androidx.leanback.preference.LeanbackSettingsFragmentCompat;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SwitchPreference;
import androidx.preference.SeekBarPreference;
import androidx.recyclerview.widget.RecyclerView;
import com.android.tv.settings.MainFragment;
import com.android.tv.settings.MainSettings;
import com.android.tv.twopanelsettings.TwoPanelSettingsFrameLayout;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowValueAnimator;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33, qualifiers="w960dp-h540dp-land-television-xhdpi")
public class CardThemeUiTest {
    private static void layout(Activity activity) {
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 1920, 1080);
        decor.getViewTreeObserver().dispatchOnGlobalLayout();
        shadowOf(Looper.getMainLooper()).idleFor(300, TimeUnit.MILLISECONDS);
    }

    private static View row(RecyclerView list, String title) {
        for (int i = 0; i < list.getChildCount(); i++) {
            View view = list.getChildAt(i);
            TextView label = view.findViewById(android.R.id.title);
            if (label != null && title.contentEquals(label.getText())) return view;
        }
        throw new AssertionError("Visible row missing: " + title + "; children=" + list.getChildCount());
    }

    private static CompoundButton checkable(View view) {
        if (view instanceof CompoundButton) return (CompoundButton) view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                CompoundButton found = checkable(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    @Test public void realMainSettingsRetainsNineRoutesWithCardsAndOnlySettingsTitle() {
        MainSettings activity = Robolectric.buildActivity(MainSettings.class).setup().visible().get();
        MainFragment fragment = (MainFragment) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        layout(activity);
        NativeCardTheme.list(fragment.getListView(), NativeCardTheme.palette(activity));
        assertEquals("Настройки", fragment.getPreferenceScreen().getTitle());
        PreferenceCategory category = fragment.findPreference(StockMainSettingsMenu.CATEGORY);
        assertEquals(9, category.getPreferenceCount());
        for (int i = 0; i < 9; i++) {
            assertEquals(NativePage.ROOT.get(i).title, category.getPreference(i).getTitle());
            assertEquals(NativePage.ROOT.get(i).fragment, category.getPreference(i).getFragment());
        }
        View network = row(fragment.getListView(), "Wi-Fi и сеть");
        assertTrue(network.getBackground() instanceof InsetDrawable);
        TextView title = network.findViewById(android.R.id.title);
        assertEquals(Typeface.create("sans-serif-medium", Typeface.NORMAL), title.getTypeface());
        View heading = activity.findViewById(NativeCardTheme.resourceId(activity, "decor_title"));
        assertEquals("Настройки", ((TextView) heading).getText());
        assertEquals(android.view.Gravity.CENTER, ((TextView) heading).getGravity());
        assertFalse(allText(fragment.getView()).contains("FlixTone"));
        assertFalse(allText(fragment.getView()).contains("D11"));
        assertFalse(allText(fragment.getView()).contains("Назад"));
        View power = row(fragment.getListView(), "Питание");
        assertTrue("The ninth root row must fit below the compact header",
                power.getBottom() <= fragment.getListView().getHeight() - fragment.getListView().getPaddingBottom());
        // An untitled grouping row must not acquire a new blank heading from card styling.
        View group = fragment.getListView().findViewHolderForAdapterPosition(0).itemView;
        assertEquals(0, group.getMinimumHeight());
        assertEquals(0, group.getPaddingTop());
    }

    private static String allText(View view) {
        if (view == null) return "";
        if (view instanceof TextView) return ((TextView) view).getText().toString();
        StringBuilder result = new StringBuilder();
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++)
            result.append(allText(((ViewGroup) view).getChildAt(i))).append('\n');
        return result.toString();
    }

    @Test public void paneInsetsKeepExactNavigatorWidthAndAreIdempotent() {
        Activity context = Robolectric.buildActivity(Activity.class).setup().get();
        TwoPanelSettingsFrameLayout host = new TwoPanelSettingsFrameLayout(context);
        host.setLayoutParams(new LinearLayout.LayoutParams(1008, ViewGroup.LayoutParams.MATCH_PARENT));
        host.setPaddingRelative(104, 0, 224, 0);
        LinearLayout panel = new LinearLayout(context);
        host.addView(panel, new FrameLayout.LayoutParams(-1, -1));
        int sum = host.getPaddingStart() + host.getPaddingEnd();
        NativeCardTheme.preparePaneHost(host);
        NativeCardTheme.panel(panel, NativeCardTheme.palette(context));
        assertEquals(1008, host.getLayoutParams().width);
        assertEquals(sum, host.getPaddingStart() + host.getPaddingEnd());
        assertEquals(NativeCardTheme.dp(context, 24), host.getPaddingEnd());
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) panel.getLayoutParams();
        assertEquals(-1, params.width);
        assertEquals(NativeCardTheme.dp(context, 24), params.topMargin);
        assertEquals(NativeCardTheme.dp(context, 24), params.bottomMargin);
        assertTrue(panel.getClipToOutline());
        assertTrue(panel.getBackground() instanceof NativeCardTheme.RoundedSurface);
        Object original = panel.getBackground();
        NativeCardTheme.preparePaneHost(host);
        NativeCardTheme.panel(panel, NativeCardTheme.palette(context));
        assertSame(original, panel.getBackground());
        assertEquals(sum, host.getPaddingStart() + host.getPaddingEnd());
        // Exact TwoPanelSettingsFragment animates backgroundColor during navigation.
        host.setBackgroundColor(Color.RED);
        panel.setBackgroundColor(Color.BLUE);
        assertSame(original, panel.getBackground());
        assertEquals(NativeCardTheme.palette(context).surface, ((ColorDrawable) panel.getBackground()).getColor());
        assertEquals(Color.TRANSPARENT, ((ColorDrawable) host.getBackground()).getColor());
    }

    public static final class MenuActivity extends FragmentActivity {
        @Override protected void onCreate(Bundle state) {
            setTheme(androidx.leanback.R.style.Theme_Leanback);
            super.onCreate(state);
            NativeOverlayWindow.apply(this);
            getSupportFragmentManager().beginTransaction().replace(android.R.id.content, new Menu()).commitNow();
        }
    }

    public static final class StockPaneActivity extends FragmentActivity {
        @Override protected void onCreate(Bundle state) {
            setTheme(androidx.leanback.R.style.Theme_Leanback);
            super.onCreate(state);
            NativeOverlayWindow.apply(this);
            getSupportFragmentManager().beginTransaction()
                    .replace(android.R.id.content, new StockPane()).commitNow();
        }
    }

    /** Real AndroidX outer host used by the installed 8054, including its stock elevation/viewport. */
    public static final class StockPane extends LeanbackSettingsFragmentCompat {
        @Override public View onCreateView(android.view.LayoutInflater inflater, ViewGroup container, Bundle state) {
            View root = super.onCreateView(inflater, container, state);
            View pane = root.findViewById(NativeCardTheme.resourceId(requireContext(), "settings_preference_fragment_container"));
            ViewGroup.LayoutParams params = pane.getLayoutParams();
            // Exact-8054 lb_settings_pane_width, independent of the test dependency's resource version.
            params.width = NativeCardTheme.dp(requireContext(), 360);
            pane.setLayoutParams(params);
            return root;
        }
        @Override public void onPreferenceStartInitialScreen() { startPreferenceFragment(new MainFragment()); }
        @Override public boolean onPreferenceStartFragment(PreferenceFragmentCompat caller, Preference item) {
            return false;
        }
        @Override public boolean onPreferenceStartScreen(PreferenceFragmentCompat caller, PreferenceScreen screen) {
            return false;
        }
    }

    private static ViewGroup stockPane(Activity activity) {
        return activity.findViewById(NativeCardTheme.resourceId(activity, "settings_preference_fragment_container"));
    }

    private static void settle(Activity activity) {
        // Host insets can change the following layout. Exercise that real second pass too.
        for (int i = 0; i < 3; i++) layout(activity);
    }

    @Test public void actualLeanbackHostKeepsTheWholePanelInsideIts360dpViewport() {
        StockPaneActivity activity = Robolectric.buildActivity(StockPaneActivity.class).setup().visible().get();
        settle(activity);
        ViewGroup host = stockPane(activity);
        assertNotNull(host);
        View frame = host.findViewById(NativeCardTheme.resourceId(activity, "main_frame"));
        assertEquals("Panel must fit its actual parent, not the full display", 0, frame.getLeft());
        assertEquals(host.getWidth(), frame.getWidth());
        assertEquals(host.getHeight(), frame.getHeight());
        assertEquals(NativeCardTheme.dp(activity, 24), host.getTop());
        assertEquals(1920 - NativeCardTheme.dp(activity, 24), host.getRight());
        assertEquals(1080 - NativeCardTheme.dp(activity, 24), host.getBottom());
        TextView heading = host.findViewById(NativeCardTheme.resourceId(activity, "decor_title"));
        Rect visible = new Rect();
        assertTrue(heading.getGlobalVisibleRect(visible));
        assertEquals(heading.getWidth(), visible.width());
        assertEquals(heading.getHeight(), visible.height());
        assertEquals(NativeCardTheme.panelElevation(activity), host.getElevation(), 0f);
        assertTrue(host.getElevation() > 0f);
        host.draw(new Canvas(Bitmap.createBitmap(host.getWidth(),host.getHeight(),Bitmap.Config.ARGB_8888)));
        android.graphics.Outline shadow=new android.graphics.Outline();host.getOutlineProvider().getOutline(host,shadow);
        assertFalse(shadow.isEmpty());assertTrue(shadow.getAlpha()>0f);
        assertEquals(0f, frame.getElevation(), 0f);
    }

    @Test public void nestedPageAndBackKeepClippingOnTheOuterHost() {
        StockPaneActivity activity = Robolectric.buildActivity(StockPaneActivity.class).setup().visible().get();
        settle(activity);
        StockPane navigator = (StockPane) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        ViewGroup host = stockPane(activity);
        Object background = host.getBackground();
        navigator.startPreferenceFragment(new NativeSections.System());
        navigator.getChildFragmentManager().executePendingTransactions();
        settle(activity);
        View frame = host.findViewById(NativeCardTheme.resourceId(activity, "main_frame"));
        assertEquals(0, frame.getLeft());
        assertEquals(host.getWidth(), frame.getWidth());
        TextView heading = host.findViewById(NativeCardTheme.resourceId(activity, "decor_title"));
        assertEquals("Настройки системы", heading.getText());
        assertEquals(android.view.Gravity.CENTER, heading.getGravity());
        assertEquals(0, heading.getScrollX());
        assertTrue(heading.getLayout().getLineLeft(0) >= 0);
        assertTrue(host.getClipChildren());
        assertTrue(host.getClipToPadding());
        assertTrue(host.getClipToOutline());
        // Simulate an intermediate stock slide; its content must remain inside the fixed viewport.
        frame.setTranslationX(-host.getWidth() / 2f);
        Rect visible = new Rect(), bounds = new Rect();
        assertTrue(frame.getGlobalVisibleRect(visible));
        assertTrue(host.getGlobalVisibleRect(bounds));
        assertTrue(bounds.contains(visible));
        frame.setTranslationX(0f);
        navigator.getChildFragmentManager().popBackStackImmediate();
        settle(activity);
        assertSame(background, host.getBackground());
        assertEquals(NativeCardTheme.panelElevation(activity), host.getElevation(), 0f);
        assertTrue(host.getElevation() > 0f);
        host.draw(new Canvas(Bitmap.createBitmap(host.getWidth(),host.getHeight(),Bitmap.Config.ARGB_8888)));
        android.graphics.Outline shadow=new android.graphics.Outline();host.getOutlineProvider().getOutline(host,shadow);
        assertFalse(shadow.isEmpty());assertTrue(shadow.getAlpha()>0f);
        assertEquals("Настройки", ((TextView) host.findViewById(
                NativeCardTheme.resourceId(activity, "decor_title"))).getText());
    }

    @Test public void titleOnlyRowsAreCenteredWithoutAnInvisibleSummaryGap() {
        StockPaneActivity activity = Robolectric.buildActivity(StockPaneActivity.class).setup().visible().get();
        settle(activity);
        StockPane navigator = (StockPane) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        MainFragment fragment = (MainFragment) navigator.getChildFragmentManager().getFragments().get(0);
        View row = row(fragment.getListView(), "Bluetooth");
        TextView title = row.findViewById(android.R.id.title);
        assertFalse(title.getIncludeFontPadding());
        Rect bounds = new Rect();
        title.getDrawingRect(bounds);
        ((ViewGroup) row).offsetDescendantRectToMyCoords(title, bounds);
        assertEquals(row.getHeight() / 2f, bounds.exactCenterY(), 1f);
        assertEquals(0, ((ViewGroup.MarginLayoutParams) title.getLayoutParams()).bottomMargin);
    }

    @Test public void wrappedStockWifiGlyphUsesTheMenuPaletteAfterRebinding() {
        MainSettings activity = Robolectric.buildActivity(MainSettings.class).setup().visible().get();
        MainFragment fragment = (MainFragment) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        Preference wifi = fragment.findPreference("projectorsoft_root_NETWORK");
        android.graphics.drawable.StateListDrawable glyph = new android.graphics.drawable.StateListDrawable();
        glyph.addState(new int[]{}, new ColorDrawable(Color.BLACK));
        wifi.setIcon(glyph);
        settle(activity);
        RecyclerView list = fragment.getListView();
        list.getViewTreeObserver().dispatchOnPreDraw();
        View wifiRow = row(list, "Wi-Fi и сеть");
        android.widget.ImageView icon = wifiRow.findViewById(android.R.id.icon);
        NativeCardTheme.Palette palette = NativeCardTheme.palette(activity);
        assertNotNull(icon.getImageTintList());
        assertEquals(palette.text, icon.getImageTintList().getColorForState(
                new int[]{android.R.attr.state_enabled}, Color.MAGENTA));
        assertEquals(palette.surface, icon.getImageTintList().getColorForState(
                new int[]{android.R.attr.state_enabled, android.R.attr.state_focused}, Color.MAGENTA));
        PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) list.getAdapter();
        adapter.onBindViewHolder((PreferenceViewHolder) list.getChildViewHolder(wifiRow),
                list.getChildAdapterPosition(wifiRow));
        list.getViewTreeObserver().dispatchOnPreDraw();
        assertEquals(palette.text, icon.getImageTintList().getDefaultColor());
        activity.finish();
    }

    @Test public void wifiFixDoesNotTintUnrelatedFullColorArtwork() {
        MenuActivity activity = Robolectric.buildActivity(MenuActivity.class).setup().visible().get();
        settle(activity);
        Menu fragment = (Menu) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        Preference extra = new Preference(activity);
        extra.setTitle("Цветной значок приложения");
        extra.setIcon(new ColorDrawable(Color.GREEN));
        fragment.getPreferenceScreen().addPreference(extra);
        settle(activity);
        fragment.getListView().getViewTreeObserver().dispatchOnPreDraw();
        View view = row(fragment.getListView(), "Цветной значок приложения");
        android.widget.ImageView artwork = view.findViewById(android.R.id.icon);
        assertNull(artwork.getImageTintList());
        activity.finish();
    }

    @Test public void standalonePanelUsesParentWidthAndRecomputesAfterResize() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout host = new FrameLayout(activity);
        FrameLayout panel = new FrameLayout(activity);
        host.addView(panel, new FrameLayout.LayoutParams(-1, -1));
        host.layout(0, 0, 640, 1000);
        NativeCardTheme.panel(panel, NativeCardTheme.palette(activity));
        assertEquals(640 - NativeCardTheme.dp(activity, 48), panel.getLayoutParams().width);
        host.layout(0, 0, 520, 1000);
        NativeCardTheme.panel(panel, NativeCardTheme.palette(activity));
        assertEquals(520 - NativeCardTheme.dp(activity, 48), panel.getLayoutParams().width);
    }

    public static final class Menu extends LeanbackPreferenceFragmentCompat {
        final AtomicInteger writes = new AtomicInteger();
        SwitchPreference toggle;
        Preference disabled;
        SeekBarPreference bar;
        @Override public void onCreatePreferences(Bundle state, String key) {
            PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(requireContext());
            screen.setTitle("Тест настроек");
            setPreferenceScreen(screen);
            PreferenceCategory category = new PreferenceCategory(requireContext());
            category.setTitle("Группа");
            screen.addPreference(category);
            toggle = new SwitchPreference(requireContext());
            toggle.setTitle("Переключатель");
            toggle.setPersistent(false);
            toggle.setChecked(true);
            toggle.setOnPreferenceChangeListener((item, next) -> { writes.incrementAndGet(); return true; });
            category.addPreference(toggle);
            disabled = new Preference(requireContext());
            disabled.setTitle("Недоступное значение");
            disabled.setEnabled(false);
            category.addPreference(disabled);
            ListPreference options = new ListPreference(requireContext());
            options.setTitle("Длинное название параметра для проверки переноса строк");
            options.setEntries(new String[]{"Первый", "Второй"});
            options.setEntryValues(new String[]{"1", "2"});
            options.setPersistent(false);
            options.setValue("1");
            category.addPreference(options);
            bar = new SeekBarPreference(requireContext());
            bar.setTitle("Полоса эквалайзера");
            bar.setPersistent(false);
            bar.setMin(0);
            bar.setMax(100);
            bar.setValue(42);
            bar.setOnPreferenceChangeListener((item, next) -> { writes.incrementAndGet(); return true; });
            category.addPreference(bar);
        }
    }

    @Test public void stylingPreservesCheckedStateDisabledStateAndActualChangeListener() {
        MenuActivity activity = Robolectric.buildActivity(MenuActivity.class).setup().visible().get();
        layout(activity);
        Menu fragment = (Menu) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        Preference.OnPreferenceChangeListener listener = fragment.toggle.getOnPreferenceChangeListener();
        NativeCardTheme.Palette palette = NativeCardTheme.palette(activity);
        NativeCardTheme.list(fragment.getListView(), palette);
        View row = row(fragment.getListView(), "Переключатель");
        CompoundButton widget = checkable(row);
        assertNotNull(widget);
        assertTrue(widget.isChecked());
        assertFalse(widget.isDuplicateParentStateEnabled());
        assertTrue(fragment.toggle.isChecked());
        assertEquals(42, fragment.bar.getValue());
        assertFalse(fragment.disabled.isEnabled());
        assertEquals(0, fragment.writes.get());
        assertSame(listener, fragment.toggle.getOnPreferenceChangeListener());
        assertTrue(row.performClick());
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, fragment.writes.get());
        assertFalse(fragment.toggle.isChecked());
        fragment.getListView().getViewTreeObserver().dispatchOnPreDraw();
        TextView label = row.findViewById(android.R.id.title);
        assertEquals(palette.surface, label.getTextColors().getColorForState(
                new int[]{android.R.attr.state_enabled, android.R.attr.state_focused}, Color.MAGENTA));
        if (widget instanceof android.widget.Switch) {
            android.widget.Switch toggle = (android.widget.Switch) widget;
            int[] checked = {android.R.attr.state_enabled, android.R.attr.state_checked};
            assertNotEquals(toggle.getThumbTintList().getColorForState(checked, 0),
                    toggle.getTrackTintList().getColorForState(checked, 0));
        }
    }

    @Test public void adapterRebindAndNewRowKeepTheirValuesAndCardStyling() {
        MenuActivity activity = Robolectric.buildActivity(MenuActivity.class).setup().visible().get();
        layout(activity);
        Menu fragment = (Menu) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        RecyclerView list = fragment.getListView();
        View view = row(list, "Переключатель");
        int position = list.getChildAdapterPosition(view);
        PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) list.getAdapter();
        PreferenceViewHolder holder = (PreferenceViewHolder) list.getChildViewHolder(view);
        fragment.toggle.setSummary("Обновлено извне");
        adapter.onBindViewHolder(holder, position);
        list.getViewTreeObserver().dispatchOnPreDraw();
        assertTrue(view.getBackground() instanceof InsetDrawable);
        assertEquals("Обновлено извне", ((TextView) view.findViewById(android.R.id.summary)).getText());
        assertTrue(fragment.toggle.isChecked());
        Preference extra = new Preference(activity);
        extra.setTitle("Новое устройство");
        fragment.getPreferenceScreen().addPreference(extra);
        layout(activity);
        NativeCardTheme.list(list, NativeCardTheme.palette(activity));
        assertTrue(row(list, "Новое устройство").getBackground() instanceof InsetDrawable);
        assertEquals(0, fragment.writes.get());
    }

    @Test public void dialogKeepsItsConfirmationCallbackAndCanCloseNormally() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        AtomicInteger confirmations = new AtomicInteger();
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Подтверждение")
                .setMessage("Сообщение").setNegativeButton("Отмена", null)
                .setPositiveButton("Продолжить", (item, which) -> confirmations.incrementAndGet()).show();
        NativeCardTheme.styleDialog(dialog);
        assertTrue(dialog.getWindow().getDecorView().getBackground() instanceof GradientDrawable);
        int headingId = activity.getResources().getIdentifier("alertTitle", "id", "android");
        TextView heading = dialog.getWindow().getDecorView().findViewById(headingId);
        assertNotNull(heading);
        assertEquals("Подтверждение", heading.getText());
        assertEquals(android.view.Gravity.CENTER, heading.getGravity());
        assertEquals(0, confirmations.get());
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, confirmations.get());
        assertFalse(dialog.isShowing());
    }

    @Test public void televisionPaletteMatchesExactInstallerLightThemeEvenInNightMode() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Configuration config = new Configuration(activity.getResources().getConfiguration());
        config.uiMode = Configuration.UI_MODE_TYPE_TELEVISION | Configuration.UI_MODE_NIGHT_YES;
        Context context = activity.createConfigurationContext(config);
        NativeCardTheme.Palette palette = NativeCardTheme.palette(context);
        Context installer = new ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert);
        android.content.res.TypedArray expected = installer.obtainStyledAttributes(new int[]{android.R.attr.colorAccent});
        assertEquals(expected.getColor(0, Color.MAGENTA), palette.accent);
        expected.recycle();
    }

    @Test public void openingUses190msOnceAndDoesNotWriteSystemSettings() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout content = activity.findViewById(android.R.id.content);
        FrameLayout root = new FrameLayout(activity);
        root.setId(NativeOverlayWindow.TWO_PANEL_ROOT);
        content.addView(root, new FrameLayout.LayoutParams(-1, -1));
        String baseline = Settings.Global.getString(activity.getContentResolver(), "animator_duration_scale");
        NativeOverlayWindow.apply(activity);
        layout(activity);
        assertEquals(190, root.animate().getDuration());
        assertEquals(0f, root.getTranslationX(), .1f);
        assertEquals(1f, root.getAlpha(), .01f);
        NativeOverlayWindow.apply(activity);
        root.getViewTreeObserver().dispatchOnGlobalLayout();
        assertEquals(0f, root.getTranslationX(), .1f);
        assertEquals(baseline, Settings.Global.getString(activity.getContentResolver(), "animator_duration_scale"));
        assertEquals(Color.TRANSPARENT, ((ColorDrawable) root.getBackground()).getColor());
    }

    @Implements(ValueAnimator.class)
    public static final class DisabledAnimations extends ShadowValueAnimator {
        @Implementation public static boolean areAnimatorsEnabled() { return false; }
    }

    @Test @Config(shadows=DisabledAnimations.class)
    public void disabledAnimationsKeepThePanelImmediatelyVisible() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        root.setId(NativeOverlayWindow.TWO_PANEL_ROOT);
        ((FrameLayout) activity.findViewById(android.R.id.content)).addView(root);
        NativeOverlayWindow.apply(activity);
        layout(activity);
        assertEquals(0f, root.getTranslationX(), .1f);
        assertEquals(1f, root.getAlpha(), .01f);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void renderProductionRootAndSoundForVisualReview() throws Exception {
        for (Class<? extends Activity> type : new Class[]{MainSettings.class, SoundSettingsActivity.class,
                BluetoothSettingsActivity.class, SourcesSettingsActivity.class}) {
            Activity activity = Robolectric.buildActivity(type).setup().visible().get();
            layout(activity);
            androidx.fragment.app.Fragment fragment = ((FragmentActivity) activity)
                    .getSupportFragmentManager().findFragmentById(android.R.id.content);
            if (fragment instanceof LeanbackPreferenceFragmentCompat) {
                RecyclerView list = ((LeanbackPreferenceFragmentCompat) fragment).getListView();
                for (int i = 0; i < list.getChildCount(); i++) {
                    View candidate = list.getChildAt(i);
                    if (candidate.isFocusable() && candidate.isEnabled()) {
                        candidate.requestFocus();
                        candidate.setSelected(true); // explicit preview selection; no preference click/write
                        break;
                    }
                }
                list.getViewTreeObserver().dispatchOnPreDraw();
            }
            Bitmap bitmap = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(Color.rgb(20, 25, 30));
            activity.getWindow().getDecorView().draw(canvas);
            java.io.File output = new java.io.File("build/ui-evidence/cards-235-" + type.getSimpleName() + ".png");
            output.getParentFile().mkdirs();
            try (java.io.FileOutputStream stream = new java.io.FileOutputStream(output)) {
                assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream));
            }
            bitmap.recycle();
            activity.finish();
        }
        try (java.io.FileOutputStream stream = new java.io.FileOutputStream("build/ui-evidence/cards-235-origin.txt")) {
            stream.write("JVM native graphics render of production views and AndroidX; stock Activity ABI fixtures, not a projector screenshot.\n"
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void renderActualLeanbackHostAndNestedPages() throws Exception {
        StockPaneActivity activity = Robolectric.buildActivity(StockPaneActivity.class).setup().visible().get();
        settle(activity);
        StockPane host = (StockPane) activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        StringBuilder geometry = new StringBuilder();
        for (int page = 0; page < 3; page++) {
            if (page != 0) {
                host.startPreferenceFragment(page == 1 ? new NativeSections.System() : new NativeSections.Projection());
                host.getChildFragmentManager().executePendingTransactions();
                settle(activity);
            }
            TextView title = stockPane(activity).findViewById(NativeCardTheme.resourceId(activity, "decor_title"));
            geometry.append(page).append(" title=").append(title.getText())
                    .append(" bounds=").append(title.getLeft()).append(',').append(title.getTop())
                    .append('-').append(title.getRight()).append(',').append(title.getBottom())
                    .append(" scrollX=").append(title.getScrollX())
                    .append(" translationX=").append(title.getTranslationX())
                    .append(" lineLeft=").append(title.getLayout().getLineLeft(0))
                    .append(" lineWidth=").append(title.getLayout().getLineWidth(0)).append('\n');
            Bitmap bitmap = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(Color.rgb(20, 25, 30));
            activity.getWindow().getDecorView().draw(canvas);
            java.io.File output = new java.io.File("build/ui-evidence/cards-236-stock-host-" + page + ".png");
            output.getParentFile().mkdirs();
            try (java.io.FileOutputStream stream = new java.io.FileOutputStream(output)) {
                assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream));
            }
            bitmap.recycle();
        }
        try (java.io.FileOutputStream stream = new java.io.FileOutputStream("build/ui-evidence/cards-236-stock-host-geometry.txt")) {
            stream.write(geometry.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        activity.finish();
    }
}
