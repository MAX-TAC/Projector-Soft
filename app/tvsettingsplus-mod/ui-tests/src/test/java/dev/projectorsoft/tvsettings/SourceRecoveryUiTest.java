package dev.projectorsoft.tvsettings;

import android.app.ActivityManager;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implements;
import org.robolectric.annotation.Implementation;
import org.robolectric.shadows.ShadowProcess;
import org.robolectric.shadows.ShadowSystemProperties;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33,shadows=SourceRecoveryUiTest.Snapshot.class)
public class SourceRecoveryUiTest {
    static final String TARGET="com.coolux.source";
    static final String SERVICE=TARGET+".service.TimeService";
    Context context;
    @Implements(ActivityManager.class)
    public static class Snapshot {
        static List<ActivityManager.RunningServiceInfo> entries;
        @Implementation protected List<ActivityManager.RunningServiceInfo> getRunningServices(int max) {
            assertEquals(Integer.MAX_VALUE,max);
            return entries;
        }
    }
    @Before public void setup() {
        context=RuntimeEnvironment.getApplication();
        ShadowProcess.setUid(1000);
        context.getApplicationInfo().uid=1000;
        ShadowSystemProperties.override("ro.rjpj.machine.id","8054");
        PackageInfo target=new PackageInfo();target.packageName=TARGET;
        target.applicationInfo=new ApplicationInfo();target.applicationInfo.packageName=TARGET;
        target.applicationInfo.uid=1000;target.applicationInfo.enabled=true;
        target.applicationInfo.flags=ApplicationInfo.FLAG_SYSTEM;
        shadowOf(context.getPackageManager()).installPackage(target);
        ServiceInfo info=new ServiceInfo();info.name=SERVICE;info.packageName=TARGET;
        info.enabled=true;info.applicationInfo=target.applicationInfo;
        shadowOf(context.getPackageManager()).addOrUpdateService(info);
        Snapshot.entries=new ArrayList<>();
        ActivityManager.RunningServiceInfo own=new ActivityManager.RunningServiceInfo();
        own.service=new ComponentName(context.getPackageName(),KuSourceRecoveryService.class.getName());
        Snapshot.entries.add(own);
    }
    void legacy(int state) {
        PackageInfo p=new PackageInfo();p.packageName="com.my.settings";
        p.applicationInfo=new ApplicationInfo();p.applicationInfo.packageName=p.packageName;
        p.applicationInfo.uid=1000;p.applicationInfo.enabled=true;
        shadowOf(context.getPackageManager()).installPackage(p);
        context.getPackageManager().setApplicationEnabledSetting(p.packageName,state,0);
    }
    @Test public void absentLegacyAndDisabledLegacyActivateButEnabledDoesNot() {
        assertTrue(KuSourceRecoveryBootReceiver.needsReplacement(context));
        legacy(PackageManager.COMPONENT_ENABLED_STATE_ENABLED);
        assertFalse(KuSourceRecoveryBootReceiver.needsReplacement(context));
        context.getPackageManager().setApplicationEnabledSetting("com.my.settings",3,0);
        assertTrue(KuSourceRecoveryBootReceiver.needsReplacement(context));
    }
    @Test public void ordinaryUidCannotInterpretFilteredAbsenceAsRetirement() {
        ShadowProcess.setUid(10123);context.getApplicationInfo().uid=10123;
        assertFalse(KuSourceRecoveryBootReceiver.needsReplacement(context));
    }
    @Test public void disabledTargetNeverGetsStarted() {
        context.getPackageManager().setComponentEnabledSetting(new ComponentName(TARGET,SERVICE),2,0);
        assertFalse(KuSourceRecoveryBootReceiver.needsReplacement(context));
    }
    @Test public void stoppedTargetRecoversEvenWhenNoOtherServiceOfItsPackageExists() {
        KuSourceRecoveryService service=Robolectric.buildService(KuSourceRecoveryService.class).create().get();
        assertEquals(Service.START_STICKY,service.onStartCommand(null,0,1));
        ReflectionHelpers.callInstanceMethod(service,"verifyAndRecover");
        Intent started=shadowOf(RuntimeEnvironment.getApplication()).getNextStartedService();
        assertNotNull(started);assertEquals(new ComponentName(TARGET,SERVICE),started.getComponent());
        ReflectionHelpers.callInstanceMethod(service,"verifyAndRecover");
        assertNull(shadowOf(RuntimeEnvironment.getApplication()).getNextStartedService());
        service.onDestroy();
    }
    @Test public void runningTargetAndUnavailableSnapshotDoNotCauseDuplicateStart() {
        KuSourceRecoveryService service=Robolectric.buildService(KuSourceRecoveryService.class).create().get();
        ActivityManager.RunningServiceInfo running=new ActivityManager.RunningServiceInfo();
        running.service=new ComponentName(TARGET,SERVICE);Snapshot.entries.add(running);
        ReflectionHelpers.callInstanceMethod(service,"verifyAndRecover");
        assertNull(shadowOf(RuntimeEnvironment.getApplication()).getNextStartedService());
        Snapshot.entries=null;
        ReflectionHelpers.callInstanceMethod(service,"verifyAndRecover");
        assertNull(shadowOf(RuntimeEnvironment.getApplication()).getNextStartedService());
        service.onDestroy();
    }
    @Test public void packageUpdateStartsReplacementWithoutChangingSettings() {
        android.provider.Settings.System.putInt(context.getContentResolver(),"screen_off_timeout",1234);
        new KuSourceRecoveryBootReceiver().onReceive(context,new Intent(Intent.ACTION_MY_PACKAGE_REPLACED));
        assertNotNull(shadowOf(RuntimeEnvironment.getApplication()).getNextStartedService());
        assertEquals(1234,android.provider.Settings.System.getInt(context.getContentResolver(),"screen_off_timeout",0));
    }
}
