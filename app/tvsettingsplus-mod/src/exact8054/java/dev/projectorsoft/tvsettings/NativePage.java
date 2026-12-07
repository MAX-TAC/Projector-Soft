package dev.projectorsoft.tvsettings;

import java.util.List;

/** Root order and the matching Activity and preview fragment. */
public enum NativePage {
    NETWORK("Wi-Fi и сеть","com.android.tv.settings.connectivity.NetworkActivity",
            "com.android.tv.settings.connectivity.NetworkFragment"),
    BLUETOOTH("Bluetooth","com.android.tv.settings.MainSettings",NativeBluetoothPage.class.getName()),
    SOURCES("Источники","com.android.tv.settings.system.InputsActivity",NativeSections.Sources.class.getName()),
    PROJECTION("Проекция","com.android.tv.settings.projector.ProjectionActivity",NativeSections.Projection.class.getName()),
    PICTURE("Изображение","com.android.tv.settings.partnercustomizer.picture.PictureActivity",NativeSections.Picture.class.getName()),
    SOUND("Звук","com.android.tv.settings.device.sound.SoundActivity",NativeSections.Sound.class.getName()),
    APPS("Приложения","com.android.tv.settings.device.apps.AppsActivity",
            "com.android.tv.settings.device.apps.AppsFragment"),
    SCREENSAVER("Заставка","com.android.tv.settings.device.display.daydream.DaydreamActivity",
            "com.android.tv.settings.device.display.daydream.DaydreamFragment"),
    SYSTEM("Настройки системы","com.android.tv.settings.MainSettings",NativeSections.System.class.getName()),
    HDMI_CEC("HDMI-CEC","com.android.tv.settings.partnercustomizer.inputs.InputsActivity",
            "com.android.tv.settings.partnercustomizer.inputs.InputsFragment"),
    EQUALIZER("Эквалайзер","com.android.tv.settings.device.sound.SoundActivity",NativeSections.Equalizer.class.getName()),
    POWER("Питание","com.android.tv.settings.partnercustomizer.power.PowerActivity",NativeSections.Power.class.getName()),
    COLOR_TEMPERATURE("Цветовая температура","com.android.tv.settings.partnercustomizer.picture.PictureActivity",NativeSections.ColorTemperature.class.getName()),
    COLOR_TUNER("Цветокоррекция","com.android.tv.settings.partnercustomizer.picture.PictureActivity",NativeSections.ColorTuner.class.getName()),
    LANGUAGE_INPUT("Язык и ввод","com.android.tv.settings.MainSettings",NativeSections.LanguageInput.class.getName()),
    BOOT_APP("Приложение при включении","com.android.tv.settings.system.InputsActivity",NativeSections.BootApp.class.getName()),
    KEYBOARD("Клавиатура","com.android.tv.settings.inputmethod.KeyboardActivity",NativeSections.Keyboard.class.getName()),
    ACCOUNTS("Учётные записи","com.android.tv.settings.accounts.AccountsActivity",NativeSections.Accounts.class.getName());

    static final List<NativePage> ROOT = List.of(NETWORK, BLUETOOTH, SOURCES, PROJECTION,
            PICTURE, SOUND, APPS, SCREENSAVER, SYSTEM, POWER);

    final String title;
    final String activityName;
    final String fragment;

    NativePage(String title,String activityName,String fragment) {
        this.title=title;
        this.activityName=activityName;
        this.fragment=fragment;
    }
}
