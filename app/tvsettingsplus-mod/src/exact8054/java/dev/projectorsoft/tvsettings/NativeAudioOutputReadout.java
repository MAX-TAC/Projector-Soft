package dev.projectorsoft.tvsettings;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.util.Log;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import java.util.ArrayList;
import java.util.List;

/**
 * Non-mutating Android 13 media route readout. Uses the public API 33
 * getAudioDevicesForAttributes(USAGE_MEDIA), not Bluetooth bonded devices.
 * ARC/eARC is never inferred from a generic vendor policy port alone.
 */
final class NativeAudioOutputReadout {
    static final String KEY = "projectorsoft_media_output_status";
    private static final String TAG = "TvSettingsPlusMOD";
    private static final AudioAttributes MEDIA =
            new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build();

    private NativeAudioOutputReadout() {}

    static void install(Context context, PreferenceScreen screen) {
        Preference row = new Preference(context);
        row.setKey(KEY);
        row.setTitle("Вывод звука");
        row.setOrder(1000);
        row.setPersistent(false);
        row.setSelectable(false);
        screen.addPreference(row);
        refresh(context, screen);
    }

    static void refresh(Context context, PreferenceScreen screen) {
        Preference row = screen.findPreference(KEY);
        if (row == null) return;
        AudioManager audio = context.getSystemService(AudioManager.class);
        if (audio == null || !"8054".equals(OemHdmiPortInfo.machineId())) {
            row.setSummary("Аудиомаршрут недоступен");
            return;
        }
        try {
            List<AudioDeviceInfo> routed = audio.getAudioDevicesForAttributes(MEDIA);
            List<String> activeNames = new ArrayList<>();
            if (routed != null) for (AudioDeviceInfo device : routed) {
                if (device != null) {
                    String text=name(device);
                    String format=audio.isMusicActive() ? NativeAudioStreamInfo.read(device) : null;
                    activeNames.add(format==null ? text : text+" · "+format);
                }
            }
            row.setSummary(activeNames.isEmpty() ? "Устройство вывода не определено" : String.join("\n",activeNames));
        } catch (RuntimeException | LinkageError error) {
            Log.w(TAG, "Media output readout unavailable", error);
            row.setSummary("Аудиомаршрут недоступен для чтения");
        }
    }

    static boolean speakerOnly(AudioManager audio) {
        if (audio == null) return false;
        try {
            List<AudioDeviceInfo> routed = audio.getAudioDevicesForAttributes(MEDIA);
            return routed != null && routed.size() == 1 && routed.get(0) != null
                    && routed.get(0).getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER;
        } catch (RuntimeException | LinkageError unavailable) {
            return false;
        }
    }

    static String label(int type, String productName) {
        if (type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) return "Встроенные динамики";
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
            return productName == null || productName.trim().isEmpty()
                    ? "Bluetooth A2DP" : productName;
        if (type == AudioDeviceInfo.TYPE_HDMI_ARC) return "HDMI ARC";
        if (type == AudioDeviceInfo.TYPE_HDMI_EARC) return "HDMI eARC";
        if (type == AudioDeviceInfo.TYPE_HDMI) return "HDMI";
        if (type == AudioDeviceInfo.TYPE_LINE_DIGITAL) return "S/PDIF";
        if (type == AudioDeviceInfo.TYPE_USB_DEVICE || type == AudioDeviceInfo.TYPE_USB_HEADSET) return "USB-аудио";
        if (type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || type == AudioDeviceInfo.TYPE_WIRED_HEADSET) return "Проводные наушники";
        if (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER) return "Bluetooth LE Audio";
        return "Внешнее аудиоустройство";
    }

    private static String name(AudioDeviceInfo device) {
        CharSequence product = device.getProductName();
        String text=label(device.getType(),null);
        String name=product==null ? "" : product.toString().trim();
        if(device.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) text="Bluetooth A2DP";
        if(device.getType()!=AudioDeviceInfo.TYPE_BUILTIN_SPEAKER && !name.isEmpty()
                && !name.equals(android.os.Build.MODEL) && !name.equalsIgnoreCase("Unknown") && !name.equalsIgnoreCase(text))
            text+=" · "+name;
        // A generic audio address is NOT a verified physical HDMI1/2 mapping.
        return text;
    }
}
