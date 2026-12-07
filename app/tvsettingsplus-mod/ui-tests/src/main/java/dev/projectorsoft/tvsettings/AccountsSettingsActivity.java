package dev.projectorsoft.tvsettings;

/** Accounts screen rendered as a fragment, so the background stays visible. */
public final class AccountsSettingsActivity extends ModSettingsActivity {
    @Override protected NativePage page() { return NativePage.ACCOUNTS; }
}