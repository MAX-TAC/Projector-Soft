package dev.projectorsoft.tvsettings;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import java.lang.reflect.Proxy;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Inline UI for the original HID/A2DP scanner, bonding and connection engine. */
final class NativeBluetoothDiscovery {
    static final String CATEGORY="projectorsoft_nearby_bluetooth";
    interface Engine {
        void start() throws Exception;
        List<BluetoothDevice> devices() throws Exception;
        int status() throws Exception;
        BluetoothDevice target() throws Exception;
        void pair(BluetoothDevice device) throws Exception;
        void dispose() throws Exception;
    }
    interface Factory {Engine open(Runnable changed)throws Exception;}
    private final Context context;
    private final java.util.function.BooleanSupplier available;
    private final Factory factory;
    private final PreferenceCategory category;
    private final Preference message;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Map<String,Preference> rows=new LinkedHashMap<>();
    private Engine engine;
    private boolean visible;
    private final Runnable expire=()->stop(true);
    NativeBluetoothDiscovery(Context context,PreferenceScreen screen,java.util.function.BooleanSupplier available) {
        this(context,screen,available,changed->new OemEngine(context,changed));
    }
    NativeBluetoothDiscovery(Context context,PreferenceScreen screen,java.util.function.BooleanSupplier available,Factory factory) {
        this.context=context;this.available=available;this.factory=factory;
        category=new PreferenceCategory(context);category.setKey(CATEGORY);category.setTitle("Устройства рядом");category.setOrder(15);screen.addPreference(category);
        message=new Preference(context);message.setKey("projectorsoft_nearby_message");message.setSelectable(false);message.setOrder(Integer.MAX_VALUE);category.addPreference(message);
    }
    void start(){visible=true;update();}
    void update() {
        if(!visible)return;
        try {
            if(!available.getAsBoolean()) {stop(true);message.setTitle("Поиск недоступен: проверьте Bluetooth и разрешения");return;}
            main.removeCallbacks(expire);
            if(engine==null) {
                engine=factory.open(()->main.post(this::changed));
                engine.start();
            }
            render();
        }catch(Exception | LinkageError failure){Log.w("TvSettingsPlusMOD","Nearby Bluetooth unavailable",failure);stop(true);message.setTitle("Поиск недоступен. Используйте «Добавить устройство».");}
    }
    boolean restart() {
        if(!available.getAsBoolean())return false;
        try{if(busy()){android.widget.Toast.makeText(context,"Выполняется сопряжение",android.widget.Toast.LENGTH_SHORT).show();return true;}}
        catch(Exception ignored){}
        stop(true);update();return engine!=null;
    }
    void stop(boolean force) {
        try {
            if(engine!=null && !force && busy()) {main.removeCallbacks(expire);main.postDelayed(expire,60000);return;}
            Engine old=engine;engine=null;if(old!=null)old.dispose();
        }catch(Exception | LinkageError e){engine=null;Log.w("TvSettingsPlusMOD","Bluetooth scanner cleanup",e);}
        main.removeCallbacks(expire);
        for(Preference row:rows.values())category.removePreference(row);rows.clear();
    }
    void leave(){visible=false;stop(false);}
    private boolean busy()throws Exception {int status=engine==null?0:engine.status();return status>=2 && status<=4;}
    private void changed() {
        if(!visible){try{if(!busy())stop(true);}catch(Exception e){stop(true);}return;}
        try{render();}catch(Exception | LinkageError e){Log.w("TvSettingsPlusMOD","Bluetooth discovery refresh",e);}
    }
    private void render()throws Exception {
        if(engine==null)return;
        Map<String,BluetoothDevice> found=new LinkedHashMap<>();
        for(BluetoothDevice device:engine.devices())if(device!=null && device.getBondState()!=BluetoothDevice.BOND_BONDED)found.put(device.getAddress(),device);
        for(String address:new java.util.ArrayList<>(rows.keySet()))if(!found.containsKey(address)){category.removePreference(rows.remove(address));}
        boolean busy=busy();BluetoothDevice target=engine.target();
        for(Map.Entry<String,BluetoothDevice> item:found.entrySet()) {
            BluetoothDevice device=item.getValue();Preference row=rows.get(item.getKey());
            if(row==null){row=new Preference(context);row.setKey("projectorsoft_nearby_"+item.getKey());row.setPersistent(false);row.setIcon(android.R.drawable.stat_sys_data_bluetooth);category.addPreference(row);rows.put(item.getKey(),row);}
            String name=device.getName();row.setTitle(name==null || name.trim().isEmpty()?"Bluetooth-устройство":name);
            row.setSummary(device.equals(target) && busy?"Сопряжение и подключение…":"Выбрать для сопряжения");row.setEnabled(!busy && device.getBondState()==BluetoothDevice.BOND_NONE);
            row.setOnPreferenceClickListener(p->{pair(device);return true;});
        }
        message.setVisible(rows.isEmpty());message.setTitle(busy?"Выполняется сопряжение…":"Поиск устройств… Переведите устройство в режим сопряжения.");
    }
    private void pair(BluetoothDevice device) {
        try {
            if(!visible || !available.getAsBoolean() || engine==null || busy())return;
            if(device.getBondState()!=BluetoothDevice.BOND_NONE){render();return;}
            // Revalidate against the OEM's current scan results; no stale arbitrary address.
            boolean present=false;for(BluetoothDevice candidate:engine.devices())if(device.equals(candidate))present=true;
            if(!present){render();return;}
            engine.pair(device);render();
        }catch(Exception | LinkageError e){Log.w("TvSettingsPlusMOD","Bluetooth pairing request refused",e);android.widget.Toast.makeText(context,"Не удалось начать сопряжение",android.widget.Toast.LENGTH_LONG).show();}
    }
    static boolean mayScan(Context context,BluetoothAdapter adapter) {
        try{return adapter!=null && adapter.getState()==BluetoothAdapter.STATE_ON
                && context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)==PackageManager.PERMISSION_GRANTED
                && context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;}
        catch(RuntimeException e){return false;}
    }
    static final class OemEngine implements Engine {
        final Object pairer;final Class<?> type;
        OemEngine(Context context,Runnable changed)throws Exception {
            type=Class.forName("com.android.tv.settings.accessories.BluetoothDevicePairer");
            Class<?> listener=Class.forName(type.getName()+"$EventListener");
            Object callback=Proxy.newProxyInstance(listener.getClassLoader(),new Class<?>[]{listener},(proxy,method,args)->{
                if("statusChanged".equals(method.getName())){changed.run();return null;}
                if("hashCode".equals(method.getName()))return System.identityHashCode(proxy);
                if("equals".equals(method.getName()))return args!=null && args.length==1 && proxy==args[0];
                return "Nearby Bluetooth listener";
            });
            pairer=type.getConstructor(Context.class,listener).newInstance(context,callback);
        }
        public void start()throws Exception {type.getMethod("disableAutoPairing").invoke(pairer);type.getMethod("start").invoke(pairer);}
        @SuppressWarnings("unchecked") public List<BluetoothDevice> devices()throws Exception{return (List<BluetoothDevice>)type.getMethod("getAvailableDevices").invoke(pairer);}
        public int status()throws Exception{return (Integer)type.getMethod("getStatus").invoke(pairer);}
        public BluetoothDevice target()throws Exception{return (BluetoothDevice)type.getMethod("getTargetDevice").invoke(pairer);}
        public void pair(BluetoothDevice device)throws Exception {type.getMethod("startPairing",BluetoothDevice.class).invoke(pairer,device);type.getMethod("disableAutoPairing").invoke(pairer);}
        public void dispose()throws Exception {type.getMethod("dispose").invoke(pairer);}
    }
}
