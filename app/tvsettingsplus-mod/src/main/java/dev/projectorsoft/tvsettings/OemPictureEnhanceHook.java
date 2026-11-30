package dev.projectorsoft.tvsettings;

import android.content.Context;
import android.provider.Settings;
import android.util.Log;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

/** Legacy inline AISR control. A provider readback does not prove an active video algorithm.
 * The owner excluded the Live Tone menu entry; the OEM implementation/state are preserved. */
public final class OemPictureEnhanceHook {
    private static final String TAG = "TvSettingsPlusMOD";

    private static final String KEY_AISR = "tv_picture_video_aisr";

    /** AISR уровни: 0 = выкл, далее усиление по возрастанию. */
    private static final String[] AISR_ENTRIES = {
            "Выключен", "Низкий", "Средний", "Высокий"
    };
    private static final String[] AISR_VALUES = {"0", "1", "2", "3"};


    private OemPictureEnhanceHook() {}

    public static void install(Context ctx, Object group, Class<?> preferenceClass) {
        try {
            addList(ctx, group, preferenceClass,
                    "projectorsoft_aisr", "Улучшение детализации (AISR)",
                    "Обработка деталей видеосигнала.",
                    KEY_AISR, AISR_ENTRIES, AISR_VALUES, 0, 225);

        } catch (Throwable e) {
            Log.w(TAG, "PictureEnhance UI unavailable", e);
        }
    }

    private static void addList(Context ctx, Object group, Class<?> preferenceClass,
                                String prefKey, String title, String summary,
                                String oemKey, String[] entries, String[] values,
                                int fallback, int order) throws Exception {
        Class<?> listPref = Class.forName("androidx.preference.ListPreference");
        Object item = listPref.getConstructor(Context.class).newInstance(ctx);
        preferenceClass.getMethod("setKey", String.class).invoke(item, prefKey);
        preferenceClass.getMethod("setTitle", CharSequence.class).invoke(item, title);
        preferenceClass.getMethod("setSummary", CharSequence.class).invoke(item, summary);
        preferenceClass.getMethod("setOrder", int.class).invoke(item, order);
        preferenceClass.getMethod("setPersistent", boolean.class).invoke(item, true);
        listPref.getMethod("setEntries", CharSequence[].class).invoke(item, (Object) entries);
        listPref.getMethod("setEntryValues", CharSequence[].class).invoke(item, (Object) values);

        int current = Settings.Global.getInt(ctx.getContentResolver(), oemKey, fallback);
        if (current < 0) current = fallback;
        listPref.getMethod("setValue", String.class).invoke(item, String.valueOf(current));

        Class<?> listener = Class.forName("androidx.preference.Preference$OnPreferenceChangeListener");
        InvocationHandler h = (proxy, method, args) -> {
            String name = method.getName();
            if ("onPreferenceChange".equals(name) && args != null && args.length >= 2) {
                try {
                    int v = Integer.parseInt(String.valueOf(args[1]));
                    if (v < 0 || v > 3) return false;
                    boolean ok = Settings.Global.putInt(ctx.getContentResolver(), oemKey, v);
                    int back = Settings.Global.getInt(ctx.getContentResolver(), oemKey, Integer.MIN_VALUE);
                    Log.i(TAG, oemKey + "=" + v + " put=" + ok + " readback=" + back);
                    return ok && back == v;
                } catch (Throwable e) {
                    Log.w(TAG, oemKey + " write failed", e);
                    return false;
                }
            }
            if ("toString".equals(name)) return "PicEnhance:" + oemKey;
            if ("hashCode".equals(name)) return System.identityHashCode(proxy);
            if ("equals".equals(name)) return args != null && args.length > 0 && proxy == args[0];
            return false;
        };
        Object hObj = Proxy.newProxyInstance(listener.getClassLoader(), new Class<?>[]{listener}, h);
        listPref.getMethod("setOnPreferenceChangeListener", listener).invoke(item, hObj);
        group.getClass().getMethod("addPreference", preferenceClass).invoke(group, item);
    }
}
