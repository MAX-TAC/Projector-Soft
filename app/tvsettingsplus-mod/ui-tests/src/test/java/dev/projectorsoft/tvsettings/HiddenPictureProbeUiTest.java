package dev.projectorsoft.tvsettings;
import android.app.AlertDialog;
import androidx.preference.*;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
@RunWith(RobolectricTestRunner.class) @Config(sdk=33)
public class HiddenPictureProbeUiTest {
 private OemScreens243UiTest.Host host(){org.robolectric.shadows.ShadowSystemProperties.override("ro.rjpj.machine.id","8054");return Robolectric.buildActivity(OemScreens243UiTest.Host.class).setup().get();}
 private PreferenceScreen screen(android.content.Context c){return new PreferenceManager(c).createPreferenceScreen(c);}
 private Map<String,String> pending(){Map<String,String> m=new LinkedHashMap<>();m.put("probe",HiddenPictureProbe.ID);m.put("key",HiddenPictureProbe.KEY);m.put("state","RESTORE_PENDING");m.put("original","1");m.put("context","HDMI 2|16/0/1");return m;}
 @Test public void noJournalOrTerminalFailureNeverCreatesAnyProbeControlOrStartsService()throws Exception{
  OemScreens243UiTest.Host c=host();PreferenceScreen s=screen(c);HiddenPictureProbeUi.installRecovery(c,s);assertNull(s.findPreference(HiddenPictureProbeUi.ROW));
  Map<String,String> result=pending();result.put("state","NOT_SUPPORTED");new HiddenPictureProbeStore(c).save(result);HiddenPictureProbeUi.installRecovery(c,s);assertNull(s.findPreference(HiddenPictureProbeUi.ROW));assertNull(shadowOf(c).getNextStartedService());
 }
 @Test public void pendingBaselineSurvivesFreshStoreAndOpeningNeverReplaysTheProbe()throws Exception{
  OemScreens243UiTest.Host c=host();new HiddenPictureProbeStore(c).save(pending());assertEquals("1",new HiddenPictureProbeStore(c).display().get("original"));
  PreferenceScreen s=screen(c);HiddenPictureProbeUi.installRecovery(c,s);Preference row=s.findPreference(HiddenPictureProbeUi.ROW);assertNotNull(row);row.getOnPreferenceClickListener().onPreferenceClick(row);assertEquals("Закрыть",ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());assertNull(shadowOf(c).getNextStartedService());
 }
 @Test public void onlySeparateConfirmedRecoveryCanStartServiceAndNeverTheProbeAction()throws Exception{
  OemScreens243UiTest.Host c=host();new HiddenPictureProbeStore(c).save(pending());PreferenceScreen s=screen(c);HiddenPictureProbeUi.installRecovery(c,s);Preference row=s.findPreference(HiddenPictureProbeUi.ROW);
  row.getOnPreferenceClickListener().onPreferenceClick(row);ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEUTRAL).performClick();shadowOf(android.os.Looper.getMainLooper()).idle();assertNull(shadowOf(c).getNextStartedService());
  ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();shadowOf(android.os.Looper.getMainLooper()).idle();assertEquals(HiddenPictureProbeService.RESTORE,shadowOf(c).getNextStartedService().getAction());assertNull(shadowOf(c).getNextStartedService());
 }
 @Test public void activeWriterPreventsCrossProcessAtomicFileRecoveryByUi()throws Exception{
  OemScreens243UiTest.Host c=host();HiddenPictureProbeStore store=new HiddenPictureProbeStore(c);
  try(RandomAccessFile f=new RandomAccessFile(store.lockFile(),"rw");FileLock held=f.getChannel().lock()){assertEquals("RUNNING",store.display().get("state"));PreferenceScreen s=screen(c);HiddenPictureProbeUi.installRecovery(c,s);assertNull(s.findPreference(HiddenPictureProbeUi.ROW));}
 }
 @Test public void initializationFailureAndUnsupportedAreDistinct(){assertTrue(HiddenPictureProbeUi.summary(Map.of("state","NOT_SUPPORTED")).contains("недоступен"));assertFalse(HiddenPictureProbeUi.summary(Map.of("state","SET_REJECTED")).contains("недоступен"));}
 @Test public void processGuardRejectsMainProcessOtherUidLockedBootAndOtherHardware(){String own="com.android.tv.settings",probe=own+HiddenPictureProbeService.SUFFIX;assertTrue(HiddenPictureProbeService.allowed(1000,probe,own,true,"8054"));assertFalse(HiddenPictureProbeService.allowed(1000,own,own,true,"8054"));assertFalse(HiddenPictureProbeService.allowed(2000,probe,own,true,"8054"));assertFalse(HiddenPictureProbeService.allowed(1000,probe,own,false,"8054"));assertFalse(HiddenPictureProbeService.allowed(1000,probe,own,true,"8052"));}
}
