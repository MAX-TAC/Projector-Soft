package dev.projectorsoft.tvsettings;

import android.content.Context;
import android.util.Log;
import java.lang.reflect.Method;

/** Exact OEM callbacks: boot keystone and inverted TOF/accurate-focus selection. */
final class OemAdditionalProjectionPreferences {
    static final String BOOT="persist.rjpj.autokeystone.poweron";
    static final String TOF="persist.rjpj.tof.autofocus";
    static void boot(Context context,Object group,Class<?> pref) {
        if(!"8054".equals(OemHdmiPortInfo.machineId())) return;
        install(context,group,pref,"KeystoneSettingsSecondaryController","setPowerOnAutoKeystone",BOOT,"0",false,
                "projectorsoft_keystone_power_on","Автокоррекция трапеции при включении",199,null);
    }
    static void accurate(Context context,Object group,Class<?> pref) {
        if(!OemFocusPreferences.available(context)) return;
        install(context,group,pref,"FocusSettingsSecondaryController","setAccurateFocus",TOF,"1",true,
                "projectorsoft_focus_accurate","Точная фокусировка",256,"Более медленный режим автофокусировки вместо быстрого TOF-режима.");
    }
    static String decode(String raw,boolean inverted) {
        if(!"0".equals(raw) && !"1".equals(raw)) return null;
        return inverted?("0".equals(raw)?"1":"0"):raw;
    }
    private static void install(Context context,Object group,Class<?> pref,String controller,String method,
                                String property,String fallback,boolean inverted,String key,String title,int order,String help) {
        try {
            Class<?> type=Class.forName("com.android.tv.settings.uicustom.floatmenu.controller.projector."+controller);
            Object stock=type.getConstructor().newInstance();
            Method callback=type.getDeclaredMethod(method,boolean.class);callback.setAccessible(true);
            Method read=Class.forName("android.os.SystemProperties").getMethod("get",String.class,String.class);
            OemProjectionSwitches.add(context,group,pref,key,title,order,new ProjectionToggleState.Backend(){
                public String read() throws Exception {if(!"8054".equals(OemHdmiPortInfo.machineId()) || (inverted && !OemFocusPreferences.available(context)))return null;return decode((String)read.invoke(null,property,fallback),inverted);}
                public void write(boolean value) throws Exception {if(inverted && !OemFocusPreferences.available(context))throw new IllegalStateException("Focus backend changed");callback.invoke(stock,value);}
            },help);
        } catch(Exception | LinkageError error){Log.w("TvSettingsPlusMOD","OEM projection option unavailable: "+key,error);}
    }
}
