package dev.projectorsoft.tvsettings;
import android.content.Context;
import android.provider.Settings;
import androidx.preference.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowSystemProperties;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class) @Config(sdk=33,shadows=FunctionalRepairsUiTest.SerializedGlobal.class)
public class VideoProcessing247UiTest {
 static class Device implements NativeVideoProcessingPanel.Backend {
  String context="MPEG|16/0/1";int writes;boolean reject,partial;Map<String,String> values=new LinkedHashMap<>();
  Device(){for(String key:NativeVideoProcessingPanel.KEYS)values.put(key,"2");}
  public String read(String key){return values.get(key);}public String context(){return context;}
  public boolean write(String key,int v){writes++;if(!reject || partial)values.put(key,""+v);return !reject;}
 }
 Context c;PreferenceScreen screen;Device d;
 @Before public void setup(){c=RuntimeEnvironment.getApplication();screen=new PreferenceManager(c).createPreferenceScreen(c);d=new Device();ShadowSystemProperties.override("ro.rjpj.machine.id","8054");}
 @Test public void fourDistinctListsUseWordsAndNeverOverwriteExistingDefaults(){
  new NativeVideoProcessingPanel(c,screen,d);assertEquals(4,screen.getPreferenceCount());assertEquals(0,d.writes);
  for(String key:NativeVideoProcessingPanel.KEYS){ListPreference row=screen.findPreference(key);assertNotNull(row);assertArrayEquals(new String[]{"0","1","2","3"},row.getEntryValues());assertArrayEquals(NativeVideoProcessingPanel.LEVELS,row.getEntries());assertEquals("2",row.getValue());assertEquals("Средний",row.getSummary());assertFalse(row.isPersistent());assertEquals(row.getTitle(),row.getDialogTitle());}
  new NativeVideoProcessingPanel(c,screen,d);assertEquals(4,screen.getPreferenceCount());assertEquals(0,d.writes);
 }
 @Test public void everyLevelAndManualReturnUseProviderReadback(){
  new NativeVideoProcessingPanel(c,screen,d);
  for(String key:NativeVideoProcessingPanel.KEYS){ListPreference row=screen.findPreference(key);for(String value:new String[]{"0","1","3","2"}){assertFalse(row.callChangeListener(value));assertEquals(value,d.read(key));assertEquals(value,row.getValue());}}
  assertEquals(16,d.writes);
 }
 @Test public void missingAndUnknownStoredValuesStayMissingUntilExplicitSelection(){
  String key=NativeVideoProcessingPanel.KEYS[0];d.values.remove(key);new NativeVideoProcessingPanel(c,screen,d);ListPreference row=screen.findPreference(key);assertNull(row.getValue());assertEquals(0,d.writes);assertNull(d.read(key));row.callChangeListener("2");assertEquals("2",d.read(key));
 }
 @Test public void invalidTargetCannotCreateAnyWrite(){new NativeVideoProcessingPanel(c,screen,d);ListPreference row=screen.findPreference(NativeVideoProcessingPanel.KEYS[0]);for(Object bad:new Object[]{"-1","4","bad",true,null,2})row.callChangeListener(bad);assertEquals(0,d.writes);assertEquals("2",row.getValue());}
 @Test public void changedValueDuringDialogIsStaleEvenIfObserverRefreshes(){
  NativeVideoProcessingPanel panel=new NativeVideoProcessingPanel(c,screen,d);String key=NativeVideoProcessingPanel.KEYS[0];ListPreference row=screen.findPreference(key);row.getOnPreferenceClickListener().onPreferenceClick(row);d.values.put(key,"3");panel.refresh();row.callChangeListener("0");assertEquals(0,d.writes);assertEquals("3",row.getValue());
 }
 @Test public void inputOrProfileSwitchDuringDialogNeverWritesOldContext(){
  NativeVideoProcessingPanel panel=new NativeVideoProcessingPanel(c,screen,d);ListPreference row=screen.findPreference(NativeVideoProcessingPanel.KEYS[0]);row.getOnPreferenceClickListener().onPreferenceClick(row);d.context="HDMI 2|0/0/0";panel.refresh();row.callChangeListener("0");assertEquals(0,d.writes);assertEquals("2",row.getValue());
 }
 @Test public void unknownContextRejectsWritesButKeepsControlAvailable(){
  for(String unknown:new String[]{null,"UNKNOWN",""}){d.context=unknown;PreferenceScreen s=new PreferenceManager(c).createPreferenceScreen(c);new NativeVideoProcessingPanel(c,s,d);ListPreference row=s.findPreference(NativeVideoProcessingPanel.KEYS[0]);assertTrue(row.isEnabled());row.callChangeListener("1");}assertEquals(0,d.writes);
 }
 @Test public void failedAndPartialWritesDisplayActualValueWithoutAutomaticReplay(){
  new NativeVideoProcessingPanel(c,screen,d);ListPreference row=screen.findPreference(NativeVideoProcessingPanel.KEYS[0]);d.reject=true;row.callChangeListener("0");assertEquals("2",row.getValue());d.partial=true;row.callChangeListener("1");assertEquals("1",row.getValue());assertEquals(2,d.writes);
 }
 @Test public void productionAdapterReentryAndObserverReadActualGlobalWithNoUnsupportedAliases(){
  Settings.Global.putString(c.getContentResolver(),PicturePanelState.MODE,"16");Settings.Global.putString(c.getContentResolver(),PicturePanelState.TEMPERATURE,"0");Settings.Global.putString(c.getContentResolver(),PicturePanelState.HDR,"1");
  String key=NativeVideoProcessingPanel.KEYS[0];Settings.Global.putString(c.getContentResolver(),key,"2");NativeVideoProcessingPanel.Provider backend=new NativeVideoProcessingPanel.Provider(c,()->"MPEG");NativeVideoProcessingPanel panel=new NativeVideoProcessingPanel(c,screen,backend);ListPreference row=screen.findPreference(key);row.callChangeListener("3");assertEquals("3",backend.read(key));
  PreferenceScreen again=new PreferenceManager(c).createPreferenceScreen(c);new NativeVideoProcessingPanel(c,again,backend);assertEquals("3",((ListPreference)again.findPreference(key)).getValue());panel.start();Settings.Global.putInt(c.getContentResolver(),key,1);org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();assertEquals("1",row.getValue());panel.stop();
  for(String unsupported:new String[]{"tv_picture_video_noise_reduction","g_fusion_picture__dynamic_contrast","tv_picture_advance_video_deblocking","tv_picture_video_deblocking","tv_video_deblocking"})assertNull(Settings.Global.getString(c.getContentResolver(),unsupported));
 }
 @Test public void ownerRemovedEnhancersAndObsoletePagesAreAbsentWithoutResettingTheirValues(){
  Settings.Global.putString(c.getContentResolver(),"tv_picture_video_live_tone","1");Settings.Global.putString(c.getContentResolver(),"tv_picture_video_aisr","3");
  PictureSettingsActivity host=Robolectric.buildActivity(PictureSettingsActivity.class).setup().get();NativeSections.Picture page=(NativeSections.Picture)host.getSupportFragmentManager().findFragmentById(android.R.id.content);
  assertNull(page.findPreference("projectorsoft_extras_aisr"));assertNull(page.findPreference("projectorsoft_extras_live_tone"));assertNull(page.findPreference("projectorsoft_deblocking_probe"));for(String key:NativeVideoProcessingPanel.KEYS)assertTrue(page.findPreference(key) instanceof ListPreference);
  assertEquals("1",Settings.Global.getString(c.getContentResolver(),"tv_picture_video_live_tone"));assertEquals("3",Settings.Global.getString(c.getContentResolver(),"tv_picture_video_aisr"));
  for(String removed:new String[]{"HardwareStatusSettingsActivity","RemoteSettingsActivity","HdmiOneStatusActivity","HdmiTwoStatusActivity","BluetoothDevicesSettingsActivity","SoundDelaySettingsActivity","DeviceAboutSettingsActivity","MemcSettingsActivity","ModMainSettingsActivity","NativeRootFragment"}){try{Class.forName("dev.projectorsoft.tvsettings."+removed);fail(removed);}catch(ClassNotFoundException expected){}}
 }
}
