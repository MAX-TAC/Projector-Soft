package dev.projectorsoft.tvsettings;

import android.app.Activity;
import java.util.List;

/** Root order and the matching Activity and preview fragment. */
enum NativePage {
    NETWORK("Wi-Fi и сеть",NetworkSettingsActivity.class,
            "com.android.tv.settings.connectivity.NetworkFragment"),
    BLUETOOTH("Bluetooth",BluetoothSettingsActivity.class,NativeBluetoothPage.class.getName()),
    SOURCES("Источники",SourcesSettingsActivity.class,NativeSections.Sources.class.getName()),
    PROJECTION("Проекция",ProjectionSettingsActivity.class,NativeSections.Projection.class.getName()),
    PICTURE("Изображение",PictureSettingsActivity.class,NativeSections.Picture.class.getName()),
    SOUND("Звук",SoundSettingsActivity.class,NativeSections.Sound.class.getName()),
    APPS("Приложения",AppsSettingsActivity.class,
            "com.android.tv.settings.device.apps.AppsFragment"),
    SYSTEM("Настройки системы",SystemSettingsActivity.class,NativeSections.System.class.getName()),
    HDMI_CEC("HDMI-CEC",HdmiCecSettingsActivity.class,
            "com.android.tv.settings.partnercustomizer.inputs.InputsFragment"),
    EQUALIZER("Эквалайзер",EqualizerSettingsActivity.class,NativeSections.Equalizer.class.getName()),
    DELAY("Задержка звука",SoundDelaySettingsActivity.class,NativeSections.Delay.class.getName()),
    ABOUT("Об устройстве",DeviceAboutSettingsActivity.class,NativeSections.About.class.getName()),
    HARDWARE("Состояние оборудования",HardwareStatusSettingsActivity.class,NativeSections.Hardware.class.getName()),
    POWER("Питание",ProjectorPowerSettingsActivity.class,NativeSections.Power.class.getName()),
    REMOTE("Пульт управления",RemoteSettingsActivity.class,NativeSections.Remote.class.getName()),
    HDMI1_INFO("HDMI 1",HdmiOneStatusActivity.class,NativeSections.HdmiOne.class.getName()),
    HDMI2_INFO("HDMI 2",HdmiTwoStatusActivity.class,NativeSections.HdmiTwo.class.getName()),
    ACCESSORIES("Управление устройствами",BluetoothDevicesSettingsActivity.class,"com.android.tv.settings.accessories.AccessoriesFragment"),
    MEMC("MEMC",MemcSettingsActivity.class,NativeSections.Memc.class.getName()),
    COLOR_TEMPERATURE("Цветовая температура",ColorTemperatureSettingsActivity.class,NativeSections.ColorTemperature.class.getName()),
    COLOR_TUNER("Цветокоррекция",ColorTunerSettingsActivity.class,NativeSections.ColorTuner.class.getName()),
    LANGUAGE_INPUT("Язык и ввод",LanguageInputSettingsActivity.class,NativeSections.LanguageInput.class.getName()),
    BOOT_APP("Приложение при включении",BootAppPickerSettingsActivity.class,NativeSections.BootApp.class.getName()),
    KEYBOARD("Клавиатура",KeyboardSettingsActivity.class,NativeSections.Keyboard.class.getName()),
    ACCOUNTS("Учётные записи",AccountsSettingsActivity.class,NativeSections.Accounts.class.getName());

    static final List<NativePage> ROOT = List.of(NETWORK, BLUETOOTH, SOURCES, PROJECTION,
            PICTURE, SOUND, APPS, SYSTEM, POWER);

    final String title;
    final Class<? extends Activity> activity;
    final String fragment;

    NativePage(String title,Class<? extends Activity> activity,String fragment) {
        this.title=title;
        this.activity=activity;
        this.fragment=fragment;
    }
}
