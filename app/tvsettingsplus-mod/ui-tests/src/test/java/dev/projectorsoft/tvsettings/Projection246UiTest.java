package dev.projectorsoft.tvsettings;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import androidx.preference.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowSystemProperties;
import com.android.tv.settings.uicustom.floatmenu.controller.projector.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
@RunWith(RobolectricTestRunner.class) @Config(sdk=33)
public class Projection246UiTest {
 Context c; PreferenceScreen screen;
 @Before public void setup(){
  c=RuntimeEnvironment.getApplication();screen=new PreferenceManager(c).createPreferenceScreen(c);
  ShadowSystemProperties.override("ro.rjpj.machine.id","8054");
  PackageInfo p=new PackageInfo();p.packageName="com.hysd.screen";p.versionCode=4;p.applicationInfo=new ApplicationInfo();p.applicationInfo.packageName=p.packageName;p.applicationInfo.flags=ApplicationInfo.FLAG_SYSTEM;p.applicationInfo.enabled=true;
  shadowOf(c.getPackageManager()).installPackage(p);
  KeystoneSettingsSecondaryController.calls=0;KeystoneSettingsSecondaryController.refuse=false;
  FocusSettingsSecondaryController.calls=0;FocusSettingsSecondaryController.refuse=false;
 }
 String raw(String key)throws Exception{return (String)Class.forName("android.os.SystemProperties").getMethod("get",String.class,String.class).invoke(null,key,"");}
 @Test public void bootUsesExactPrivateCallbackOffOnOffWithoutChangingOtherProperties()throws Exception{
  ShadowSystemProperties.override(OemAdditionalProjectionPreferences.BOOT,"0");
  ShadowSystemProperties.override("persist.rjpj.autokeystone.move","1");
  OemAdditionalProjectionPreferences.boot(c,screen,Preference.class);
  SwitchPreference row=screen.findPreference("projectorsoft_keystone_power_on");assertNotNull(row);assertFalse(row.isChecked());assertEquals(0,KeystoneSettingsSecondaryController.calls);assertEquals(199,row.getOrder());
  for(boolean value:new boolean[]{true,false}){assertTrue(row.callChangeListener(value));assertEquals(value?"1":"0",raw(OemAdditionalProjectionPreferences.BOOT));assertEquals(value,row.isChecked());}
  assertEquals("1",raw("persist.rjpj.autokeystone.move"));assertEquals(2,KeystoneSettingsSecondaryController.calls);
 }
 @Test public void accurateFocusUsesInverseTofCallbackAndKeepsHelpAfterChanges()throws Exception{
  ShadowSystemProperties.override(OemAdditionalProjectionPreferences.TOF,"1");OemAdditionalProjectionPreferences.accurate(c,screen,Preference.class);
  SwitchPreference row=screen.findPreference("projectorsoft_focus_accurate");assertNotNull(row);assertFalse(row.isChecked());assertEquals(0,FocusSettingsSecondaryController.calls);
  for(boolean value:new boolean[]{true,false}){assertTrue(row.callChangeListener(value));assertEquals(value?"0":"1",raw(OemAdditionalProjectionPreferences.TOF));assertEquals(value,row.isChecked());assertTrue(row.getSummary().toString().contains("медленный"));}
 }
 @Test public void staleAndRefusedCallbacksShowActualStateAndReentryReadsExternalChange(){
  ShadowSystemProperties.override(OemAdditionalProjectionPreferences.BOOT,"0");OemAdditionalProjectionPreferences.boot(c,screen,Preference.class);
  SwitchPreference row=screen.findPreference("projectorsoft_keystone_power_on");ShadowSystemProperties.override(OemAdditionalProjectionPreferences.BOOT,"1");assertFalse(row.callChangeListener(false));assertEquals(0,KeystoneSettingsSecondaryController.calls);assertTrue(row.isChecked());
  KeystoneSettingsSecondaryController.refuse=true;assertFalse(row.callChangeListener(false));assertTrue(row.isChecked());
  PreferenceScreen again=new PreferenceManager(c).createPreferenceScreen(c);OemAdditionalProjectionPreferences.boot(c,again,Preference.class);assertTrue(((SwitchPreference)again.findPreference(row.getKey())).isChecked());
 }
 @Test public void malformedPropertiesNeverWriteOrInventState(){
  assertNull(OemAdditionalProjectionPreferences.decode("2",true));assertNull(OemAdditionalProjectionPreferences.decode("bad",false));
  ShadowSystemProperties.override(OemAdditionalProjectionPreferences.BOOT,"bad");OemAdditionalProjectionPreferences.boot(c,screen,Preference.class);assertNull(screen.findPreference("projectorsoft_keystone_power_on"));assertEquals(0,KeystoneSettingsSecondaryController.calls);
 }
}
