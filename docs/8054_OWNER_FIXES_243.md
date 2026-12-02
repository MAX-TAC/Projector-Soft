# Замечания к 2.41: исправления 2.43

Статус: **BUILT_UNTESTED**. Установку выполняет владелец. Агент не подключается к ADB, не переключает настройки и не запускает пробу Deblocking 2.42. Финальный комплект 2.42 сохранён без изменений.

## Изображение

Причина: PictureUserEditPolicy разрешал только SDR User=0. В exact-8054 PictureModeFragment.getEntriesValue строит HDR значения как min+i. У HDR10 User имеет номер 16 в сообщении владельца, а не 0. Новый OemPictureModes читает getMinMaxConfigValue для HLG/HDR10+/HDR10 и исходный массив подписей через PreferenceConfigUtils.getArrayIdsByCustomer. Первый элемент семейства — User; роль не определяется по переводу названия. Допуск проверяет и семейство, и фактическую таблицу. При смене режима кеш пересчитывается.

NativePicturePanel использует эту таблицу для summary и User-only ручных регулировок. Вместо «Выбрать профиль · 16» показывает название; при недоступном каталоге остаётся обычное «Выбрать профиль», без неверной подписи. Штатный PictureModeFragment и его полный callback остаются. NativeOemScreens удаляет только отображаемый суффикс (HDR10)/(HDR10Plus)/(HDR10+), сохраняя key/value/listeners. HDR-флаг не отключается. UNKNOWN/source/stale/readback/PictureStateTransaction не ослаблены. Заводские пресеты по-прежнему выбираются, ручные PQ только User. Температура/RGB имеет отдельный User=0 и не связана с номером picture mode.

## Звук

Удалён переход на пустой дополнительный экран задержки. Поддерживаемые штатным профилем регуляторы встроены внизу «Звука», перед статусом выхода:

- Задержка встроенных динамиков: sound_speaker_delay → SettingObserver → g_audio__speaker_delay.
- Задержка цифрового выхода (S/PDIF): sound_spdif_delay → SettingObserver → g_audio__spdif_delay.

Преобразование ms/native10ms, исходные диапазоны, readback и защита контекста SoundDelayState сохранены. Профиль OEM определяет наличие регулятора; скрытая функция не принудительно включается. Это не регулировка Bluetooth и не доказанная общая задержка HDMI/eARC. Legacy Delay Activity сохранена для совместимости, пустой переход из обычной навигации убран.

В самом низу — «Вывод звука», read-only. AudioManager.getAudioDevicesForAttributes(USAGE_MEDIA) возвращает маршрут медиазвука, а не список сопряжённых/доступных устройств. Обновление каждые 2 s только пока страница открыта. Название реального устройства дополняет тип, если оно предоставлено Android. При воспроизведении опционально читается active AudioPortConfig: это формат выхода Android, а не кодек файла. Если конфигурация отсутствует/недоступна, формат пропускается. Supported encodings/channels не выдаются за текущий поток. TrueHD/MAT не объявляются Atmos. Физический номер HDMI1/2 из generic address не угадывается. Без реального системного сообщения порт и codec не обещаются.

Первичные API: [AudioDeviceInfo](https://developer.android.com/reference/android/media/AudioDeviceInfo), [AOSP13 AudioDeviceInfo.getPort](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/android-13.0.0_r1/media/java/android/media/AudioDeviceInfo.java), [AOSP13 AudioPort.activeConfig](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/android-13.0.0_r1/media/java/android/media/AudioPort.java). Hidden system API используется только для чтения; исключение не ломает показ маршрута.

## Питание

OemStockUserSettings.installSwitchOffTimer предпочитает исходный TimerFragment внутри текущего MainSettings вместо TimerSetActivity со старой оболочкой. Оригинальные обработчики/расписание не переписаны. Его вложенные системные диалоги времени сохраняются; физическая визуальная приёмка нужна.

Добавлен штатный NetworkWakeConfigsFragment: WOL/WoWLAN/WoPacket, исходные MtkNetworkManager callback, условия доступности сети и OEM предупреждение об энергопотреблении. Это пробуждение в домашней сети, не доступ из интернета. Подтверждённого отдельного OEM выключателя «отключение по WAN» пока не найдено; WoPacket — пробуждение, не выключение. Фиктивная настройка не добавляется. Владелец уточнил: требуется домашняя Wi-Fi/LAN, не интернет.

## HDMI-CEC

Сохранён полный InputsFragment и связанные callback CompatibleApis/MtkTvCecAnBase, включая eARC/AutoDeviceOff. Только внутри этого экрана невидимы категории connected_inputs/standby_inputs/disconnected_inputs (универсальные 4 HDMI/Composite) и повтор tv_input_hdmi_edid_version. Их объекты не удаляются, внутренние OEM ссылки сохраняются. После динамического refresh видимость повторно нормализуется. Реальный список CEC-устройств cec_dev_list остаётся. Sources по-прежнему содержит два HW6/HW7 и единственный EDID.

## Проверки и приёмка

Расширен exact ABI-check: min+i/HLG/HDR10+/HDR10, исходные CEC keys, TimerFragment и NetworkWakeConfigsFragment, все три callback сетевого пробуждения. Локально проверка на сохранённой точной декомпиляции PASS.

Добавлены Android13/Robolectric проверки: производственный адаптер HDR User16→Factory17→User16 и неизменность значений при открытии; HLG/HDR+ offsets, ошибочные диапазоны/массивы; удаление суффиксов без изменения key/callback; повторное скрытие CEC категорий с сохранением обработчика; реальный media route вместо available outputs; отсутствие выдуманных Atmos/HDMI1; формат выхода; inline sound layout; embedded timer route; исходный network wake route. Это программная проверка, не аппаратная приёмка.

После успешного CI владелец проверяет: текущий профиль имеет нормальное имя, User допускает регулировку и readback, заводской профиль выбирается; температура/RGB отдельно; нижний статус звука при динамиках/BT/eARC; CEC без дублей; таймер в общей панели. Сетевое пробуждение/изменения питания проверять отдельно, не во время фильма. Не заявлять результат этих аппаратных тестов до отчёта владельца.

Откат UI: предыдущий сохранённый APK владельцем по отдельному согласованию. Автоматического replay настроек или сброса нет; перед ручным тестом записать текущий профиль/значение и вернуть их с пульта. Native SDK probe 2.42 остаётся одноразовым и требует отдельного явного запуска.

## Подтверждённый выпуск

Исходный коммит [795e0f1](https://github.com/MAX-TAC/Projector-Soft/commit/795e0f12f0f6ac27037131b29239734b539f81a5).
[Exact46956326660](https://github.com/MAX-TAC/Projector-Soft/actions/runs/46956326660) и [AndroidX46956326880](https://github.com/MAX-TAC/Projector-Soft/actions/runs/46956326880) успешны. Локально пересчитаны20XML: **156/0/0/0**. Source-safety + Windows/Linux preflight46956326763 PASS; OEM46936473117 PASS на том же production9d6093f (следующие0262c4c/795e0f1 меняют только тесты/документ).

[Подписанный APK artifact15646797263](https://github.com/MAX-TAC/Projector-Soft/actions/runs/46956326660/artifacts/15646797263), versionCode243 / MOD2.43 / OEMversionName1.0.
APK SHA256: `3481ff307700a0226303cf81a6be795ceac7137071d04600a73304d686de4c2f`.
ZIP SHA256: `ddc53484c195a7683d91df692ac5f1045d9a7d171c8f981b525a3a5942357213`.
Подпись v3 STOCK `c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8`.
В CI оригинальные Manifest/компоненты/15stockDEX/ресурсы и expectedclasses13diff PASS. Локально source/SHA256SUMS/версияAXML/ZIPdigest совпали, все16DEX (включая ранее исправленныйclasses13), кроме новогоmoduleclasses17, идентичны2.42. На устройстве не устанавливалось/не проверялось.

Первый новый тест имел опечатку PowerSettingsActivity (исправлено0262c4c). Затем CI обнаружил устаревшее ожидание заголовка «Входы» вместо «HDMI-CEC» (795e0f1). Один отдельный прогон столкнулся с MavenHTTP429; финальные UI и Exact прошли полностью. Проверки не отключались.
