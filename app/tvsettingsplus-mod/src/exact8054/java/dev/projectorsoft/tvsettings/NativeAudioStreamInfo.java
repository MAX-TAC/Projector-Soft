package dev.projectorsoft.tvsettings;

import android.media.AudioDeviceInfo;
import android.media.AudioFormat;

/** Read the active Android output-port configuration, never the device's capability arrays. */
final class NativeAudioStreamInfo {
    static String read(AudioDeviceInfo device) {
        try {
            // AOSP Android13 system API. Missing/unpopulated OEM fields mean unknown,
            // not PCM/Atmos guessed from supported encodings or receiver branding.
            Object port=AudioDeviceInfo.class.getMethod("getPort").invoke(device);
            Object config=port.getClass().getMethod("activeConfig").invoke(port);
            if(config==null) return null;
            int format=(Integer)config.getClass().getMethod("format").invoke(config);
            int mask=(Integer)config.getClass().getMethod("channelMask").invoke(config);
            return describe(format,mask);
        } catch(Exception | LinkageError unavailable) {return null;}
    }
    static String describe(int encoding,int channelMask) {
        String codec;
        switch(encoding) {
            case AudioFormat.ENCODING_PCM_16BIT: case AudioFormat.ENCODING_PCM_8BIT:
            case AudioFormat.ENCODING_PCM_FLOAT: case AudioFormat.ENCODING_PCM_24BIT_PACKED:
            case AudioFormat.ENCODING_PCM_32BIT: codec="PCM";break;
            case AudioFormat.ENCODING_AC3:codec="Dolby Digital";break;
            case AudioFormat.ENCODING_E_AC3:codec="Dolby Digital Plus";break;
            case AudioFormat.ENCODING_E_AC3_JOC:codec="Dolby Digital Plus / Atmos";break;
            case AudioFormat.ENCODING_DOLBY_TRUEHD:codec="Dolby TrueHD";break;
            case AudioFormat.ENCODING_DOLBY_MAT:codec="Dolby MAT";break;
            case AudioFormat.ENCODING_DTS:codec="DTS";break;
            case AudioFormat.ENCODING_DTS_HD:codec="DTS-HD";break;
            default:return null;
        }
        String channels=channelMask==AudioFormat.CHANNEL_OUT_STEREO ? "2.0"
                :channelMask==AudioFormat.CHANNEL_OUT_MONO ? "1.0"
                :channelMask==AudioFormat.CHANNEL_OUT_5POINT1 ? "5.1"
                :channelMask==AudioFormat.CHANNEL_OUT_7POINT1_SURROUND ? "7.1" : null;
        return "Формат выхода Android: "+codec+(channels==null?"":" "+channels);
    }
}
