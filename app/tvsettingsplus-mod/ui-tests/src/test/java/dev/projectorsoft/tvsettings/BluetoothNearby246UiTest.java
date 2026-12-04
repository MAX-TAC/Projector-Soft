package dev.projectorsoft.tvsettings;
import android.bluetooth.*;
import android.content.Context;
import android.os.Looper;
import androidx.preference.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import java.util.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
@RunWith(RobolectricTestRunner.class) @Config(sdk=33)
public class BluetoothNearby246UiTest {
 static class Engine implements NativeBluetoothDiscovery.Engine {
  List<BluetoothDevice> found=new ArrayList<>();int status=1,starts,pairs,disposes;BluetoothDevice target;
  public void start(){starts++;}public List<BluetoothDevice> devices(){return found;}public int status(){return status;}public BluetoothDevice target(){return target;}
  public void pair(BluetoothDevice d){pairs++;target=d;status=2;}public void dispose(){disposes++;}
 }
 Context c;PreferenceScreen screen;Engine engine;NativeBluetoothDiscovery discovery;Runnable changed;boolean available;int opens;
 @Before public void setup(){c=RuntimeEnvironment.getApplication();screen=new PreferenceManager(c).createPreferenceScreen(c);engine=new Engine();available=true;discovery=new NativeBluetoothDiscovery(c,screen,()->available,callback->{opens++;changed=callback;return engine;});}
 BluetoothDevice device(String address,int bond){BluetoothDevice d=BluetoothAdapter.getDefaultAdapter().getRemoteDevice(address);shadowOf(d).setBondState(bond);return d;}
 Preference row(BluetoothDevice d){return screen.findPreference("projectorsoft_nearby_"+d.getAddress());}
 @Test public void stableIndividualRowsExcludeBondedAndPairOnlyAfterExplicitClick(){
  BluetoothDevice a=device("10:20:30:40:50:01",BluetoothDevice.BOND_NONE),b=device("10:20:30:40:50:02",BluetoothDevice.BOND_BONDED);
  engine.found.addAll(Arrays.asList(a,a,b));discovery.start();assertEquals(1,opens);assertEquals(1,engine.starts);assertEquals(0,engine.pairs);assertNotNull(row(a));assertNull(row(b));Preference original=row(a);
  engine.found.add(device("10:20:30:40:50:03",BluetoothDevice.BOND_NONE));changed.run();shadowOf(Looper.getMainLooper()).idle();assertSame(original,row(a));
  original.getOnPreferenceClickListener().onPreferenceClick(original);assertEquals(1,engine.pairs);assertSame(a,engine.target);assertFalse(row(a).isEnabled());assertTrue(row(a).getSummary().toString().contains("подключение"));
 }
 @Test public void staleAndExternallyBondingDeviceCannotStartPairing(){
  BluetoothDevice a=device("10:20:30:40:50:01",BluetoothDevice.BOND_NONE);engine.found.add(a);discovery.start();Preference stale=row(a);engine.found.clear();stale.getOnPreferenceClickListener().onPreferenceClick(stale);assertEquals(0,engine.pairs);assertNull(row(a));
  engine.found.add(a);discovery.update();shadowOf(a).setBondState(BluetoothDevice.BOND_BONDING);row(a).getOnPreferenceClickListener().onPreferenceClick(row(a));assertEquals(0,engine.pairs);assertFalse(row(a).isEnabled());
 }
 @Test public void adapterOffNeverConstructsEngineAndTurningOffDisposesOnlyOwnScanner(){
  available=false;discovery.start();assertEquals(0,opens);available=true;discovery.update();assertEquals(1,opens);available=false;discovery.update();assertEquals(1,engine.disposes);assertEquals(0,engine.pairs);
 }
 @Test public void pairedDeviceMovesOutOfNearbyWithoutRecreatingRemainingRow(){
  BluetoothDevice a=device("10:20:30:40:50:01",BluetoothDevice.BOND_NONE),b=device("10:20:30:40:50:02",BluetoothDevice.BOND_NONE);engine.found.addAll(Arrays.asList(a,b));discovery.start();Preference kept=row(b);shadowOf(a).setBondState(BluetoothDevice.BOND_BONDED);changed.run();shadowOf(Looper.getMainLooper()).idle();assertNull(row(a));assertSame(kept,row(b));
 }
 @Test public void leaveStopsIdleScanButKeepsInFlightOemPairingUntilCompletion(){
  discovery.start();engine.status=3;discovery.leave();assertEquals(0,engine.disposes);engine.status=5;changed.run();shadowOf(Looper.getMainLooper()).idle();assertEquals(1,engine.disposes);assertEquals(0,engine.pairs);
 }
 @Test public void explicitRestartDoesNotStartSecondPairerWhileBusy(){
  discovery.start();engine.status=2;assertTrue(discovery.restart());assertEquals(1,opens);assertEquals(0,engine.disposes);engine.status=1;discovery.leave();assertEquals(1,engine.disposes);
 }
}
