package com.android.tv.settings.projector;

import dev.projectorsoft.tvsettings.NativePage;
import dev.projectorsoft.tvsettings.SectionSettingsActivity;

/** Projector geometry entry; existing native controls and OEM callbacks are retained. */
public final class ProjectionActivity extends SectionSettingsActivity {
    @Override protected NativePage page() { return NativePage.PROJECTION; }
}
