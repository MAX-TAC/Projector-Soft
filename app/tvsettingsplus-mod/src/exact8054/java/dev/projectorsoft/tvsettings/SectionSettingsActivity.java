package dev.projectorsoft.tvsettings;

import android.os.Bundle;
import androidx.fragment.app.Fragment;
import com.android.tv.settings.TvSettingsActivity;
import com.android.tv.settings.overlay.FlavorUtils;

/** Original Android TV host for projector-only sections without a STOCK Activity. */
public abstract class SectionSettingsActivity extends TvSettingsActivity {
    protected abstract NativePage page();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        NativeOverlayWindow.apply(this);
        overridePendingTransition(0, 0);
    }

    @Override protected Fragment createSettingsFragment() {
        return FlavorUtils.getFeatureFactory(this).getSettingsFragmentProvider()
                .newSettingsFragment(page().fragment, new Bundle());
    }

    @Override protected boolean isStartupVerificationRequired() { return true; }
}
