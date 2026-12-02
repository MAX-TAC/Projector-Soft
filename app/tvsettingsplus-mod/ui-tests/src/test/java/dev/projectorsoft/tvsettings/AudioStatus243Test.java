package dev.projectorsoft.tvsettings;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceScreen;
import com.google.common.collect.ImmutableList;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.AudioDeviceInfoBuilder;
import static org.robolectric.Shadows.shadowOf;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class AudioStatus243Test {
    @Test public void actualMediaRouteWinsOverAvailableOutputsAndRefreshesWithoutRoutingWrites() {
        org.robolectric.shadows.ShadowSystemProperties.override("ro.rjpj.machine.id","8054");
        Context context=RuntimeEnvironment.getApplication();
        AudioManager audio=context.getSystemService(AudioManager.class);
        AudioDeviceInfo speaker=AudioDeviceInfoBuilder.newBuilder().setType(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER).build();
        AudioDeviceInfo earc=AudioDeviceInfoBuilder.newBuilder().setType(AudioDeviceInfo.TYPE_HDMI_EARC).build();
        AudioAttributes media=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build();
        shadowOf(audio).setOutputDevices(java.util.List.of(speaker,earc));
        shadowOf(audio).setAudioDevicesForAttributes(media,ImmutableList.of(earc));
        PreferenceScreen screen=new PreferenceManager(context).createPreferenceScreen(context);
        NativeAudioOutputReadout.install(context,screen);
        Preference row=screen.findPreference(NativeAudioOutputReadout.KEY);
        assertFalse(row.isSelectable());assertNull(row.getOnPreferenceClickListener());
        assertTrue(row.getSummary().toString().contains("HDMI eARC"));
        assertFalse(row.getSummary().toString().contains("Встроенные динамики"));
        assertFalse(row.getSummary().toString().contains("Atmos"));
        assertFalse(row.getSummary().toString().contains("HDMI 1"));
        shadowOf(audio).setAudioDevicesForAttributes(media,ImmutableList.of(speaker));
        NativeAudioOutputReadout.refresh(context,screen);
        assertEquals("Встроенные динамики",row.getSummary());
        shadowOf(audio).setAudioDevicesForAttributes(media,ImmutableList.of());
        NativeAudioOutputReadout.refresh(context,screen);
        assertEquals("Устройство вывода не определено",row.getSummary());
    }
    @Test public void actualOutputFormatsAreSeparatedFromMovieMetadataAndDoNotInventAtmos() {
        assertEquals("Формат выхода Android: PCM 2.0",NativeAudioStreamInfo.describe(AudioFormat.ENCODING_PCM_16BIT,AudioFormat.CHANNEL_OUT_STEREO));
        assertEquals("Формат выхода Android: Dolby Digital Plus / Atmos 5.1",NativeAudioStreamInfo.describe(AudioFormat.ENCODING_E_AC3_JOC,AudioFormat.CHANNEL_OUT_5POINT1));
        assertEquals("Формат выхода Android: Dolby TrueHD 7.1",NativeAudioStreamInfo.describe(AudioFormat.ENCODING_DOLBY_TRUEHD,AudioFormat.CHANNEL_OUT_7POINT1_SURROUND));
        assertEquals("Формат выхода Android: Dolby MAT",NativeAudioStreamInfo.describe(AudioFormat.ENCODING_DOLBY_MAT,0));
        assertNull(NativeAudioStreamInfo.describe(999,AudioFormat.CHANNEL_OUT_5POINT1));
        assertNull(NativeAudioStreamInfo.read(null));
    }
}
