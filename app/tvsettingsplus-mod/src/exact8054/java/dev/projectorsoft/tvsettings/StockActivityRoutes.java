package dev.projectorsoft.tvsettings;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import androidx.fragment.app.Fragment;
import com.android.tv.settings.overlay.FlavorUtils;

/** Fixed, audited routes. Never accepts an externally supplied fragment class. */
public final class StockActivityRoutes {
    private static final String INTERNAL = "com.android.tv.settings.action.";
    private static final NativePage[] PAGES = NativePage.values();
    private static final String LEGACY = "dev.projectorsoft.tvsettings.";
    private static final String[] ALIASES = {"Network", "Bluetooth", "Sources", "Projection",
            "Picture", "Sound", "Apps", "Screensaver", "System", "HdmiCec", "Equalizer",
            "ProjectorPower", "ColorTemperature", "ColorTuner", "LanguageInput", "BootAppPicker",
            "Keyboard", "Accounts"};

    private StockActivityRoutes() {}

    static Intent intent(NativePage page) {
        return new Intent(INTERNAL + page.name()).setClassName("com.android.tv.settings", page.activityName);
    }

    /** Called before the original createSettingsFragment; null preserves its entire method. */
    public static Fragment create(Activity activity) {
        NativePage page = selectedPage(activity);
        if (page == null) return null;
        return FlavorUtils.getFeatureFactory(activity).getSettingsFragmentProvider()
                .newSettingsFragment(page.fragment, new Bundle());
    }

    static NativePage selectedPage(Activity activity) {
        Intent intent = activity.getIntent();
        if (intent == null) return null;
        String actual = activity.getClass().getName();
        String component = intent.getComponent() == null ? "" : intent.getComponent().getClassName();
        for (NativePage page : PAGES) {
            if (!page.activityName.equals(actual)) continue;
            // Only nondefault pages need an override; default routes retain OEM
            // hotkey/extras handling before the provider substitutes the root.
            if (isDefault(page)) continue;
            if ((INTERNAL + page.name()).equals(intent.getAction())
                    || (LEGACY + ALIASES[page.ordinal()] + "SettingsActivity").equals(component)) return page;
        }
        if (StockMainSettingsMenu.STOCK_MAIN.equals(actual)
                && "android.settings.BLUETOOTH_SETTINGS".equals(intent.getAction())) return NativePage.BLUETOOTH;
        return null;
    }

    private static boolean isDefault(NativePage page) {
        switch (page) {
            case BLUETOOTH: case SYSTEM: case EQUALIZER: case COLOR_TEMPERATURE:
            case COLOR_TUNER: case LANGUAGE_INPUT: case BOOT_APP: return false;
            default: return true;
        }
    }

    /** Only root provider construction is replaced; nested OEM fragments remain available. */
    public static String fragmentName(String original, Bundle args) {
        if (original == null) return null;
        switch (original) {
            case "com.android.tv.settings.partnercustomizer.picture.PictureFragment": return NativePage.PICTURE.fragment;
            case "com.android.tv.settings.device.sound.SoundFragment": return NativePage.SOUND.fragment;
            case "com.android.tv.settings.system.InputsFragment": return NativePage.SOURCES.fragment;
            case "com.android.tv.settings.partnercustomizer.power.PowerFragment":
                return args == null || args.isEmpty() ? NativePage.POWER.fragment : original;
            case "com.android.tv.settings.accounts.AccountsFragment": return NativePage.ACCOUNTS.fragment;
            case "com.android.tv.settings.inputmethod.KeyboardFragment": return NativePage.KEYBOARD.fragment;
            default: return original;
        }
    }

    public static boolean isPanelActivity(Activity activity) {
        String name=activity.getClass().getName();
        if (StockMainSettingsMenu.STOCK_MAIN.equals(name) || activity instanceof SectionSettingsActivity) return true;
        for (NativePage page:PAGES) if(page.activityName.equals(name)) return true;
        return false;
    }

    /** Return false to preserve the original superclass for every other remote key. */
    public static boolean onKeyUp(Activity activity, int key, KeyEvent event) {
        if (!isPanelActivity(activity)) return false;
        // The original root already has its own system/remote routing. Only a
        // directly selected subpage hosted by MainSettings needs wrapper behavior.
        if (StockMainSettingsMenu.STOCK_MAIN.equals(activity.getClass().getName())
                && selectedPage(activity) == null) return false;
        if (key == KeyEvent.KEYCODE_SETTINGS) {
            if (!StockMainSettingsMenu.STOCK_MAIN.equals(activity.getClass().getName())
                    || selectedPage(activity) != null)
                activity.startActivity(new Intent().setClassName("com.android.tv.settings", StockMainSettingsMenu.STOCK_MAIN)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
            return true;
        }
        if (key == KeyEvent.KEYCODE_TV_INPUT) {
            if (!NativePage.SOURCES.activityName.equals(activity.getClass().getName()))
                activity.startActivity(intent(NativePage.SOURCES));
            return true;
        }
        return false;
    }
}
