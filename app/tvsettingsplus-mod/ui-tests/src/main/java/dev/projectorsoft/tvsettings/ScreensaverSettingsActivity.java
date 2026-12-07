package dev.projectorsoft.tvsettings;

/** Compatibility entry; the main-menu row opens the original DaydreamFragment in MainSettings. */
public final class ScreensaverSettingsActivity extends ModSettingsActivity {
    @Override protected NativePage page() { return NativePage.SCREENSAVER; }
}
