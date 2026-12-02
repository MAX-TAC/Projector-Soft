package dev.projectorsoft.tvsettings;

import android.app.AlertDialog;
import android.content.Intent;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class HiddenPictureProbeUiTest {
    private HardwareStatusSettingsActivity start() {
        org.robolectric.shadows.ShadowSystemProperties.override("ro.rjpj.machine.id", "8054");
        return Robolectric.buildActivity(HardwareStatusSettingsActivity.class).setup().get();
    }
    private Preference row(HardwareStatusSettingsActivity activity) {
        NativeSections.Hardware page = (NativeSections.Hardware) activity.getSupportFragmentManager()
                .findFragmentById(android.R.id.content);
        return page.findPreference(HiddenPictureProbeUi.ROW);
    }
    @Test public void openingPageAndCancellingDialogNeverStartsAProbeOrCreatesAConfigKey() {
        HardwareStatusSettingsActivity activity = start();
        assertNotNull(row(activity)); assertNull(shadowOf(activity).getNextStartedService());
        assertTrue(row(activity).getOnPreferenceClickListener().onPreferenceClick(row(activity)));
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog(); assertNotNull(dialog);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        shadowOf(android.os.Looper.getMainLooper()).idle();
        assertNull(shadowOf(activity).getNextStartedService());
        assertNull(android.provider.Settings.Global.getString(activity.getContentResolver(), HiddenPictureProbe.KEY));
    }
    @Test public void onlyExplicitConfirmationStartsTheExplicitPrivateService() {
        HardwareStatusSettingsActivity activity = start(); Preference row = row(activity);
        row.getOnPreferenceClickListener().onPreferenceClick(row);
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        // AlertDialog dispatches its button listener through the main Handler.
        shadowOf(android.os.Looper.getMainLooper()).idle();
        Intent intent = shadowOf(activity).getNextStartedService(); assertNotNull(intent);
        assertEquals(HiddenPictureProbeService.class.getName(), intent.getComponent().getClassName());
        assertEquals(HiddenPictureProbeService.ACTION, intent.getAction());
        assertNull(shadowOf(activity).getNextStartedService());
    }
    @Test public void durableJournalSurvivesFreshStoreAndDoesNotTriggerRepeat() throws Exception {
        HardwareStatusSettingsActivity activity = start();
        Map<String, String> result = new LinkedHashMap<>();
        result.put("probe", HiddenPictureProbe.ID); result.put("original", "1"); result.put("phase", "BEFORE_SET_0");
        result.put("state", "STARTED"); assertTrue(new HiddenPictureProbeStore(activity).save(result));
        assertEquals("1", new HiddenPictureProbeStore(activity).display().get("original"));
        row(activity).getOnPreferenceClickListener().onPreferenceClick(row(activity));
        assertNull(shadowOf(activity).getNextStartedService());
        assertEquals("Закрыть", ShadowAlertDialog.getLatestAlertDialog()
                .getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
    }
    @Test public void activeWriterPreventsCrossProcessAtomicFileRecoveryByTheUi() throws Exception {
        HardwareStatusSettingsActivity activity = start(); HiddenPictureProbeStore store = new HiddenPictureProbeStore(activity);
        try (RandomAccessFile file = new RandomAccessFile(store.lockFile(), "rw"); FileLock held = file.getChannel().lock()) {
            assertEquals("RUNNING", new HiddenPictureProbeStore(activity).display().get("state"));
        }
        assertTrue(new HiddenPictureProbeStore(activity).display().isEmpty());
    }
    @Test public void unconfirmedAndUnsupportedAreDistinctFromAWorkingFeature() {
        assertTrue(HiddenPictureProbeUi.summary(Map.of("state", "NOT_SUPPORTED")).contains("недоступен"));
        assertFalse(HiddenPictureProbeUi.summary(Map.of("state", "SET_REJECTED")).contains("недоступен"));
        assertTrue(HiddenPictureProbeUi.summary(Map.of("transportConfirmed", "true")).contains("ещё нужно проверить"));
    }
    @Test public void processGuardRejectsMainProcessOtherUidLockedBootAndOtherHardware() {
        String own = "com.android.tv.settings", probe = own + HiddenPictureProbeService.SUFFIX;
        assertTrue(HiddenPictureProbeService.allowed(1000, probe, own, true, "8054"));
        assertFalse(HiddenPictureProbeService.allowed(1000, own, own, true, "8054"));
        assertFalse(HiddenPictureProbeService.allowed(2000, probe, own, true, "8054"));
        assertFalse(HiddenPictureProbeService.allowed(1000, probe, own, false, "8054"));
        assertFalse(HiddenPictureProbeService.allowed(1000, probe, own, true, "8052"));
    }
    @Test public void pendingBaselineHasASeparateConfirmedRecoveryAction() throws Exception {
        HardwareStatusSettingsActivity activity = start(); Map<String,String> result = new LinkedHashMap<>();
        result.put("probe",HiddenPictureProbe.ID); result.put("key",HiddenPictureProbe.KEY);
        result.put("state","TIMEOUT"); result.put("original","0"); result.put("context","MPEG|0/2/0");
        assertTrue(new HiddenPictureProbeStore(activity).save(result));
        row(activity).getOnPreferenceClickListener().onPreferenceClick(row(activity));
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
        shadowOf(android.os.Looper.getMainLooper()).idle();
        assertNull(shadowOf(activity).getNextStartedService());
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(android.os.Looper.getMainLooper()).idle();
        assertEquals(HiddenPictureProbeService.RESTORE,shadowOf(activity).getNextStartedService().getAction());
    }
}
