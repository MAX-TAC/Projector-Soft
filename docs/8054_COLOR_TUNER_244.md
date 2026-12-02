# Цветокоррекция по семи цветам —2.44

Статус до завершения CI: SOURCE_ONLY. Основной интерфейс остаётся originalMainSettings. Исправления2.43 включены; сохранённые комплекты242/243 не изменяются.

## Что реализовано

Изображение → Цвет и баланс белого → **Цветокоррекция**. Семь групп: Красный, Зелёный, Синий, Голубой, Пурпурный, Жёлтый, Телесный/Кожа. В каждой — Оттенок/Насыщенность/Яркость, native SeekBarPreference0…100, шаг1, значение рядом. 50 обозначает нейтраль. Есть цветные индикаторы групп и краткое пояснение про кожу. UI/MainSettings/Roboto/скруглённые панели сохраняются.

Отдельный штатный master tv_picture_color_tune_enable (0/1) добавлен по уточнению владельца: в исходном ТЗ ошибочно указано, что он уже реализован. Выбор picture_mode не заменяет этот ключ. В нашей ветке существующие RGB регулируют picture_red/green/blue_gain, это не тот же набор tv_picture_color_tune_gain/offset. Новая задача строго не дублирует и не добавляет gain/offset/температуру. На новую страницу добавлены21секторный параметр+разрешённый владельцемmaster, не 28 дополнительных калибровок.

## Подтверждённый OEM маршрут

[ТЗ](https://github.com/MAX-TAC/Flixtone-D11-Platform/blob/main/docs/codex-handoff/CODEX-TZ-COLOR-TUNER-SCREEN.md).
Точная оригинальная TvServices.apk SHA256 `2934ca9334afd0a2af85786aa0593d27da216086c7eb9b0c9b801f412516b77d`.
TVMenuSettingsService constructor формирует prefKeys (все22ключа включены). registerSettingObserver → TVMenuSettingsService$1.run регистрирует ContentObserver дляэтихURI. $SettingObserver.onChange → key/config lookup → updateConfigData(config,key). initMapdata содержит реальные Map.put соответствия, а не только DEX строки. updateConfigData читает Global, преобразуетInteger и вызывает TVSettingConfig.setConifg → MtkTvConfigBase.setConfigValue(String,int) → setConfigValue(-1,key,value,3).

Важная граница доказательства: Java TVSettingConfig.setConifg после nativeinvoke всегда возвращает0, **не возвращает фактический native rc**. Его0 сам по себе не доказывает аппаратный успех. Сообщение ТЗ о21native return0 учтено как результат автора; собственная аппаратная проба в этой задаче не запускалась. В MOD запись только Global, без прямых JNIsetter/DexClassLoader/setprop. Provider readback означает сохранение значения, а не измеренный эффект картинки.

Таблица: `tv_picture_color_tune_{hue,saturation,brightness}_{red,green,blue,cvan,megenta,yellow,flesh_tone}` → `g_fusion_picture__color_tuner_{hue,sat,bri}_{red,green,blue,cyan,magenta,yellow,flesh}`. Исторические cvan/megenta сохранены. Полная автоматически проверенная таблица — color-tuner-routes.txt в артефакте. verify_8054_color_tuner.py проверяет инструкции constructor/observer/Map.put/setter на exact8054вCI; закрытыйHAL не требуется повторно исследовать.

## Изменение, ошибки и сброс

ColorTunerState/NativeColorTunerPanel: setPersistent(false), никакихSharedPreferencesdefault writes. Открытие/возврат/обновление страницы ничего не записывают. Отсутствующий Global показывает50с подписью«По умолчанию», rawnull сохраняется в исходном снимке. Только явный выбор создаёт/меняет запись. Неверный raw не подменяется сохранённым50автоматически.

Перед записью сверяются все21значение+master и PictureEditContext (нативный activeinput + mode/temperature/HDR), включая повторное чтение. UNKNOWN/сменаисточника/профиля/устаревшийsnapshot не пишут. Существующий PictureStateTransaction не менялся, его whitelist не расширялся и журнал не подделывается. НовыйCMS имеет отдельную строго ограниченную таблицуGlobalключей. Температура/профили не переключаются автоматически. Регуляторы не удалены/не выключены из-за отсутствия hardwareприёмки. Независимыйmaster показывает фактическое состояние; ползунки могут сохранять профиль и при выключенномmaster, эффект ожидается при его включении.

После записи всегда отображается readback. Отказ/исключение/частичная запись/внешнее изменение не показываются как подтверждённое сохранение. Обновление по ContentObserver и при повторном входе. Никакого автоматического replay после перезапуска.

«Сбросить цветокоррекцию» требует подтверждения. Снимок берётся при открытии диалога, при подтверждении проверяется повторно. Обрабатываютсятолько21секторныйключ, master/gain/offset/профиль/геометрия не сбрасываются. На каждом шаге проверяется контекст и ожидаемыйполныйsnapshot; частичный отказ останавливает пакет и показывает число подтверждённыхпараметров+фактические значения. Это явный возврат к нейтрали50, **не durable backup/откат** ранее откалиброванного профиля. Автоматического восстановления не предусмотрено. Перед ручным сравнением владелец записывает исходные значения и возвращаетихс пульта.

## Тесты

Добавлены JVM и Android13/AndroidX: exact21keys/опечатки/границы/whitelist, повторная запись, masterOFF→ON→OFF, UNKNOWN/input/profile/masterstale, nullисходник, providerrefusal/exception/partial/lyingreadback, полный/частичныйнейтральныйсброс, noautoreplay. NativeUI:21SeekBarсшагом1, настоящаяGlobalзаписьчерезproductionadapter, повторный вход, actualreadback, подтверждение/отмена/сменаконтекстаreset, сохранениеостальныхпараметров, маршрутвMainSettingsиlifecycle.

Аппаратная приёмка отдельно: видео с нужными цветами, один параметр ±1…2→сравнение→возврат, masterOFF/ONсвозвратом, visualeffectиnative rc всуществующихлогах. Не запускать21экстремальныйтеставтоматически. ADB/установка/питание/настройки агентом не выполнялись.
