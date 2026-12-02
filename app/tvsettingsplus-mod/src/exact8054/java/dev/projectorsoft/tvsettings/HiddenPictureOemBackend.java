package dev.projectorsoft.tvsettings;

import android.content.Context;
import android.util.Log;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Objects;

/** Uses the exact SDK/HIDL classes already present in Settings, never another native namespace. */
final class HiddenPictureOemBackend implements HiddenPictureProbe.Backend {
    private static final String SDK = "com.mediatek.twoworlds.tv.";
    private final Context context;
    private final ClassLoader loader;
    private Class<?> type;
    private Object config;

    HiddenPictureOemBackend(Context context) {
        this.context = context.getApplicationContext();
        loader = context.getClassLoader();
    }
    @Override public int initialize() throws Exception {
        // getService(false) does not wait indefinitely for a missing lazy service.
        // Never instantiate DMServer: its full lifecycle also invokes DTV_START/vold.
        Class<?> rpc = Class.forName("vendor.mediatek.tv.mtkdmservice.V1_0.IMtkDmCommon", true, loader);
        Object service = rpc.getMethod("getService", boolean.class).invoke(null, false);
        if (service == null) throw new IllegalStateException("IMtkDmCommon unavailable");
        int rc = (Integer) rpc.getMethod("mtk_hidl_rpc_init").invoke(service);
        Log.i("TvSettingsPlusMOD", "DEBLOCKING rpc_init=" + rc + " class_source=APK");
        return rc;
    }
    @Override public boolean nativeBackend() throws Exception {
        Class<?> wrapper = Class.forName(SDK + "TVNativeWrapper", true, loader);
        Method emulator = wrapper.getDeclaredMethod("is_emulator"); emulator.setAccessible(true);
        if (!Boolean.FALSE.equals(emulator.invoke(null))) return false;
        type = Class.forName(SDK + "MtkTvConfig", true, loader);
        Class<?> constants = Class.forName(SDK + "common.MtkTvConfigType", false, loader);
        if (!HiddenPictureProbe.KEY.equals(constants.getField("CFG_VIDEO_VID_DEBLOCKING").get(null)))
            throw new IllegalStateException("Unexpected Deblocking SDK constant");
        config = type.getMethod("getInstance").invoke(null);
        Log.i("TvSettingsPlusMOD", "DEBLOCKING sdk_loader=" + type.getClassLoader());
        return config != null;
    }
    private int call(String method) throws Exception {
        return (Integer) type.getMethod(method, String.class).invoke(config, HiddenPictureProbe.KEY);
    }
    @Override public int range() throws Exception { return call("getMinMaxConfigValue"); }
    @Override public int enabled() throws Exception { return call("isConfigEnabled"); }
    @Override public int get() throws Exception { return call("getConfigValue"); }
    @Override public int set(int value) throws Exception {
        if (value != 0 && value != 1) throw new IllegalArgumentException("Deblocking is Boolean-only in this probe");
        return (Integer) type.getMethod("setConfigValue", String.class, int.class)
                .invoke(config, HiddenPictureProbe.KEY, value);
    }
    @Override public String context() throws Exception {
        Class<?> input = Class.forName(SDK + "MtkTvInputSource", true, loader);
        Object manager = input.getMethod("getInstance").invoke(null);
        Method name = input.getMethod("getCurrentInputSourceName");
        String before = (String) name.invoke(manager);
        Map<String, Integer> state = PicturePanelState.read(key -> OemPictureState.readStored(context, key));
        String after = (String) name.invoke(manager);
        return Objects.equals(before, after) ? PictureEditContext.identify(before, state) : null;
    }
}
