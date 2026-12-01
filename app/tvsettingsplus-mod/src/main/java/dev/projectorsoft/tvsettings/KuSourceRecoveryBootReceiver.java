package dev.projectorsoft.tvsettings;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.ComponentName;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.util.Log;
import java.lang.reflect.Method;

/**
 * Starts MOD source-safety recovery on BOOT_COMPLETED only when KuSettings,
 * the original owner of the monitor, is disabled or absent from the firmware.
 * Does not disable packages, affect fan output or alter projector hardware.
 */
public final class KuSourceRecoveryBootReceiver extends BroadcastReceiver {
    private static final String TAG="TvSettingsPlusMOD";
    private static final String LEGACY="com.my.settings";

    private static String machineId() {
        try {
            Class<?> properties=Class.forName("android.os.SystemProperties");
            Method get=properties.getMethod("get",String.class,String.class);
            Object value=get.invoke(null,"ro.rjpj.machine.id","");
            return value instanceof String ? (String)value : "";
        }catch(Exception e) {
            return "";
        }
    }

    static boolean systemCaller(Context context) {
        return android.os.Process.myUid()==1000
                && context.getApplicationInfo().uid==1000;
    }

    static boolean targetAvailable(Context context) {
        try {
            if(!systemCaller(context))return false;
            PackageManager pm=context.getPackageManager();
            ComponentName name=new ComponentName("com.coolux.source",
                    "com.coolux.source.service.TimeService");
            ServiceInfo info=pm.getServiceInfo(name,PackageManager.MATCH_DISABLED_COMPONENTS);
            ApplicationInfo app=info.applicationInfo;
            int appState=pm.getApplicationEnabledSetting(name.getPackageName());
            int serviceState=pm.getComponentEnabledSetting(name);
            return app!=null && app.uid==1000 && app.enabled && info.enabled
                    && (app.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0
                    && !KuSourceRecoveryActivationPolicy.explicitlyDisabled(appState)
                    && appState!=PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED
                    && !KuSourceRecoveryActivationPolicy.explicitlyDisabled(serviceState)
                    && serviceState!=PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED;
        }catch(Exception error){return false;}
    }

    // Android 13 AppsFilter exempts system app IDs; do not infer absence for an
    // ordinary app whose PackageManager results could be visibility-filtered.
    static boolean needsReplacement(Context context) {
        try {
            if(!targetAvailable(context))return false;
            PackageManager pm=context.getPackageManager();
            try {
                pm.getApplicationInfo(LEGACY,0);
            }catch(PackageManager.NameNotFoundException absent) {
                return KuSourceRecoveryActivationPolicy.automaticRecoveryAllowed(
                        machineId(),-1,true,systemCaller(context));
            }
            int state=pm.getApplicationEnabledSetting(LEGACY);
            boolean allowed=KuSourceRecoveryActivationPolicy.automaticRecoveryAllowed(
                    machineId(),state,false,systemCaller(context));
            if(!allowed && KuSourceRecoveryActivationPolicy.explicitlyDisabled(state))
                Log.w(TAG,"Automatic source recovery unavailable on unvalidated board; restore KuSettings");
            return allowed;
        }catch(IllegalArgumentException e){
            Log.w(TAG,"Legacy KuSettings state unknown; replacement not activated",e);
            return false;
        }catch(Exception e){
            Log.w(TAG,"KuSettings state not verifiable; original watchdog assumed",e);
            return false;
        }
    }

    @Override public void onReceive(Context context,Intent intent) {
        if(intent==null || !(Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())))return;
        if(!needsReplacement(context))return;
        try {
            Intent svc=new Intent(context,KuSourceRecoveryService.class);
            context.startService(svc);
        }catch(Exception e){
            Log.e(TAG,"Could not start replacement source watchdog; do not retire KuSettings",e);
        }
    }
}

