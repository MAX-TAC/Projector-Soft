"""Audited exact-8054 entry contract. No guessed STOCK Activity names."""
P = 'com.android.tv.settings.'
MAIN = P + 'MainSettings'
PROJECTION = P + 'projector.ProjectionActivity'
TARGETS = {
    'NetworkSettingsActivity': P+'connectivity.NetworkActivity',
    'BluetoothSettingsActivity': MAIN,
    'SourcesSettingsActivity': P+'system.InputsActivity',
    'ProjectionSettingsActivity': PROJECTION,
    'PictureSettingsActivity': P+'partnercustomizer.picture.PictureActivity',
    'SoundSettingsActivity': P+'device.sound.SoundActivity',
    'AppsSettingsActivity': P+'device.apps.AppsActivity',
    'SystemSettingsActivity': MAIN,
    'HdmiCecSettingsActivity': P+'partnercustomizer.inputs.InputsActivity',
    'EqualizerSettingsActivity': P+'device.sound.SoundActivity',
    'ProjectorPowerSettingsActivity': P+'partnercustomizer.power.PowerActivity',
    'ColorTemperatureSettingsActivity': P+'partnercustomizer.picture.PictureActivity',
    'ColorTunerSettingsActivity': P+'partnercustomizer.picture.PictureActivity',
    'ScreensaverSettingsActivity': P+'device.display.daydream.DaydreamActivity',
}
# Only ordinary public actions are moved. OEM hotkey filters, extras, protected
# activities, task affinities and launcher resource IDs keep their STOCK contract.
MOVE_ACTIONS = {
    'android.settings.SOUND_SETTINGS': P+'device.sound.SoundActivity',
    'com.android.settings.SOUND_SETTINGS': P+'device.sound.SoundActivity',
    'android.settings.DATE_SETTINGS': P+'system.DateTimeActivity',
}
ADD_ACTIONS = {
    MAIN: ['android.settings.SETTINGS','android.settings.BLUETOOTH_SETTINGS'],
    P+'connectivity.NetworkActivity': ['android.settings.WIFI_SETTINGS'],
}
