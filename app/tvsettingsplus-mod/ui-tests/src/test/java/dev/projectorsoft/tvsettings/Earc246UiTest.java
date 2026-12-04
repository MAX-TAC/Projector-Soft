package dev.projectorsoft.tvsettings;
import android.app.AlertDialog;
import androidx.preference.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import java.util.*;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class) @Config(sdk=33,shadows=FunctionalRepairsUiTest.SerializedGlobal.class)
public class Earc246UiTest {
 static class Device implements EarcState.Backend {
  int mode=1,cec=0,rc=0;boolean store=true,readFails,driverFails;List<String> calls=new ArrayList<>();
  public EarcState.Snapshot read(){if(readFails)throw new SecurityException();return new EarcState.Snapshot(mode,cec);}
  public int setDriver(boolean v){calls.add("driver:"+v);if(driverFails)throw new SecurityException();return rc;}
  public void enableCec(){calls.add("cec");cec=1;}
  public boolean store(int value){calls.add("store:"+value);if(store)mode=value;return store;}
 }
 @Test public void fullOemOrderAndOffLeavesCecEnabled(){
  Device d=new Device();assertEquals(EarcState.Result.CONFIRM_CEC,EarcState.change(d,d.read(),true,false));assertTrue(d.calls.isEmpty());
  assertEquals(EarcState.Result.SAVED,EarcState.change(d,d.read(),true,true));assertEquals(Arrays.asList("driver:true","cec","store:0"),d.calls);
  d.calls.clear();assertEquals(EarcState.Result.SAVED,EarcState.change(d,d.read(),false,false));assertEquals(Arrays.asList("driver:false","store:1"),d.calls);assertEquals(1,d.cec);
 }
 @Test public void staleUnknownAndReadFailureNeverWrite(){
  Device d=new Device();EarcState.Snapshot shown=d.read();d.mode=0;assertEquals(EarcState.Result.STALE,EarcState.change(d,shown,true,true));assertTrue(d.calls.isEmpty());
  assertEquals(EarcState.Result.STALE,EarcState.change(d,new EarcState.Snapshot(9,1),true,true));d.readFails=true;assertEquals(EarcState.Result.UNCONFIRMED,EarcState.change(d,shown,true,true));assertTrue(d.calls.isEmpty());
 }
 @Test public void driverRefusalAndPartialProviderFailureAreNotSuccessOrAutomaticReplay(){
  Device d=new Device();d.rc=-4;assertEquals(EarcState.Result.UNCONFIRMED,EarcState.change(d,d.read(),true,true));assertEquals(Arrays.asList("driver:true"),d.calls);assertEquals(1,d.mode);
  d.calls.clear();d.rc=0;d.store=false;assertEquals(EarcState.Result.UNCONFIRMED,EarcState.change(d,d.read(),true,true));assertEquals(1,d.mode);assertEquals(1,d.cec);assertEquals(Arrays.asList("driver:true","cec","store:0"),d.calls);
 }
 @Test public void confirmationCancelAndStaleDialogDoNotWrite(){
  OemScreens243UiTest.Host host=Robolectric.buildActivity(OemScreens243UiTest.Host.class).setup().get();Device d=new Device();NativeEarcPreference row=new NativeEarcPreference(host,d);assertTrue(d.calls.isEmpty());assertFalse(row.isChecked());
  assertFalse(row.callChangeListener(true));AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(dialog);dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();assertTrue(d.calls.isEmpty());
  row.callChangeListener(true);d.cec=1;ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();assertTrue(d.calls.isEmpty());assertFalse(row.isChecked());
 }
 @Test public void confirmedUiChangeAndFailureUseReadback(){
  OemScreens243UiTest.Host host=Robolectric.buildActivity(OemScreens243UiTest.Host.class).setup().get();Device d=new Device();d.cec=1;NativeEarcPreference row=new NativeEarcPreference(host,d);
  row.callChangeListener(true);assertTrue(row.isChecked());assertTrue(row.getSummary().toString().contains("согласование"));d.driverFails=true;row.callChangeListener(false);assertTrue(row.isChecked());
 }
 @Test public void arcAndEarcAreInSoundAndAbsentFromSources(){
  org.robolectric.shadows.ShadowSystemProperties.override("ro.rjpj.machine.id","8054");
  SoundSettingsActivity sound=Robolectric.buildActivity(SoundSettingsActivity.class).setup().get();
  NativeSections.Sound page=(NativeSections.Sound)sound.getSupportFragmentManager().findFragmentById(android.R.id.content);
  assertNotNull(page.findPreference("projectorsoft_arc_enabled"));assertNotNull(page.findPreference(NativeEarcPreference.UI_KEY));
  SourcesSettingsActivity sources=Robolectric.buildActivity(SourcesSettingsActivity.class).setup().get();
  NativeSections.Sources source=(NativeSections.Sources)sources.getSupportFragmentManager().findFragmentById(android.R.id.content);
  assertNull(source.findPreference("projectorsoft_arc_enabled"));assertNull(source.findPreference(NativeEarcPreference.UI_KEY));
 }
 @Test public void productionAdapterReadsServiceInsteadOfStaleCecFlagAndUsesExactDriver() {
  android.content.Context c=RuntimeEnvironment.getApplication();
  android.provider.Settings.Global.putString(c.getContentResolver(),EarcState.KEY,"1");
  android.provider.Settings.Global.putString(c.getContentResolver(),"hdmi_control_enabled","1");
  com.mediatek.support.androidversioncompatiblelib.CompatibleApis.enabled=false;
  com.mediatek.support.androidversioncompatiblelib.CompatibleApis.writes=0;
  com.mediatek.twoworlds.tv.MtkTvCecAnBase.calls=0;com.mediatek.twoworlds.tv.MtkTvCecAnBase.rc=0;
  NativeEarcPreference.Provider provider=new NativeEarcPreference.Provider(c);
  assertEquals(Integer.valueOf(0),provider.read().cec);assertEquals(0,com.mediatek.twoworlds.tv.MtkTvCecAnBase.calls);
  assertEquals(EarcState.Result.CONFIRM_CEC,EarcState.change(provider,provider.read(),true,false));assertEquals(0,com.mediatek.support.androidversioncompatiblelib.CompatibleApis.writes);
  assertEquals(EarcState.Result.SAVED,EarcState.change(provider,provider.read(),true,true));
  assertEquals(1,com.mediatek.twoworlds.tv.MtkTvCecAnBase.calls);assertTrue(com.mediatek.twoworlds.tv.MtkTvCecAnBase.enabled);
  assertEquals(1,com.mediatek.support.androidversioncompatiblelib.CompatibleApis.writes);assertEquals(Integer.valueOf(0),provider.read().mode);assertEquals(Integer.valueOf(1),provider.read().cec);
 }

}
