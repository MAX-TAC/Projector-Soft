# 8054 — обработка изображения, Deblocking и очистка 2.47

Статус: **BUILT_UNTESTED**, сборка и программные проверки завершены. APK2.46 и прежние комплекты сохранены; установленный на момент чтения журнала MOD —245. Агент не устанавливал APK, не запускал пробу/видео, не менял настройки, лицензии, разделы или службы проектора.

## Изменения меню

Live Tone и AISR убраны по прямому решению владельца после его визуальных проверок. Их MOD-контролы, обновление UI и старый OemPictureEnhanceHook удалены; исходные OEM-библиотеки/настройки сохранены. Значения этих параметров на проекторе не сбрасывались.

В существующую группу «Обработка изображения» добавлены четыре ListPreference, без дополнительного экрана и дублей:

| Пункт | Global | Реальный MediaTek config через TvServices |
|---|---|---|
| Шумоподавление (DNR), stock Noise Reduction | tv_picture_advance_video_dnr | g_video__vid_nr |
| Подавление MPEG-артефактов | tv_picture_advance_video_mpeg_nr | g_video__vid_mpeg_nr |
| Локальный контраст, stock Local Contrast | tv_picture_video_local_contrast_control | g_video__vid_local_contrast |
| Адаптивная яркость, stock Adaptive Luma | tv_picture_video_adaptive_luma_control | g_video__vid_luma |

Уровни:0«Выкл»,1«Низкий»,2«Средний»,3«Высокий». Рекомендуемый владельцем уровень2 не записывается автоматически. Показывается фактическое значение; отсутствующее/неизвестное не подменяется2. Запись только после явного выбора, с диапазоном, проверкой неизменности значения/источника/профиля и readback. Снимок открытого диалога сохраняется отдельно от фонового обновления: смена профиля/источника не позволяет устаревшему диалогу писать в новый контекст. UNKNOWN не допускает запись; существующие PictureStateTransaction/User-защиты ползунков не ослаблены. Новые processing-параметры не объявляются заводской калибровкой или durable backup.

Маршрут доказан не совпадениями строк: TVMenuSettingsService.prefKeys → registerContentObserver → SettingObserver.onChange → initMapdata itemIds → updateConfigData → TVSettingConfig.setConifg → MtkTvConfigBase.setConfigValue. Проверку этих четырёх маршрутов и отсутствия deblocking-алиасов выполняет tools/verify_8054_video_processing.py поверх существующего observer-verifier в exactCI.

Не добавлены tv_picture_video_noise_reduction и отдельный Dynamic Contrast. У первого реальная запись в таблице существует и ведёт в g_fusion_picture__noise_reduction, но владелец сообщает отказ-1: наличие observer не выдаётся за работающий backend. Это другой маршрут, чем DNR/g_video__vid_nr. У трёх указанных deblocking-алиасов observer отсутствует.

## Что показал настоящий журнал Deblocking

Прочитано только существующее состояние через уже доступное ADB/su. Пакет сообщает DEFAULT_TO_DEVICE_PROTECTED_STORAGE; файл находится в `/data/user_de/0/com.android.tv.settings/files/deblocking-apk-v1.json`. Отсутствие файла в `/data/user/0/...` не означает, что пробы не было.

Фрагмент реального результата установленной245:

```json
{"state":"RESTORE_PENDING","rpc_init":"0","minmax":"65536","min":"0","max":"1","enabled":"0","original":"1","context":"HDMI 2|16/0/1","set0":"-1","get0":"0","restoreRc":"-1","restoreReadback":"1","restore":"PENDING_FAILED","transportConfirmed":"false","uid":"1000","versionCode":"245"}
```

Это не обычный switch: HiddenPictureProbeUi запускал после подтверждения private HiddenPictureProbeService в отдельном `:hidden_picture_probe`, с журналом и таймаутом20s. HiddenPictureOemBackend использует SDK/HIDL-классы из classloader самого APK: IMtkDmCommon.getService(false).mtk_hidl_rpc_init → TVNativeWrapper.is_emulator → MtkTvConfig.getInstance → range/enabled/get/set именно `g_video__vid_deblocking`. Settings.Global aliases он не создаёт. Logcat-тег —TvSettingsPlusMOD, строки DEBLOCKING с фазами/результатом JSON; rpc_init и class_source логируются отдельно.

- Код RPC0 не доказывает готовность setter.
- `isConfigEnabled=0` в этом OEM-контракте означает успешный enabled-result, а не Boolean OFF: TVSettingConfig.isConfigEnabled возвращает true при native0. Диапазон65536 разбирается как min0/max1. Эти проверки в пробе уже были правильными.
- И изменение, и восстановление вернули-1(CFGR_CANT_INIT), не-4(NOT_SUPPORT). Следовательно, поддержку аппаратуры этим результатом опровергнуть нельзя, но рабочий маршрут записи из этого процесса не подтверждён.
- Get менялся даже после отклонённого set. Поэтому get0=0/restoreReadback=1 не подтверждают изменения PQ/VDEC: возможно клиентское/промежуточное состояние. Журнал правильно не объявил успех.
- Предположение «Android Context и системного UID достаточно» этим запуском не подтвердилось. Нельзя исправить это добавлением вымышленного Global-ключа или превращением-1 в успех.
- Сохранённый контекст HDMI2 не доказывает поддержку для Android-видео. Матрица SDR/HDR/входов не проверена; повторные записи для её заполнения не выполнялись.

В доступных3000строках текущего logcat нет сообщений старой пробы, а фильтр сохранённого dmesg не дал сообщений MI_CFD/KDrv/deblocking. Поэтому логов «до/после» прошлого переключения нет; достижение команды PQ/VDEC и видимый эффект не установлены. Новая проба ради логов не запускалась во время просмотра/проверок владельца.

**Решение:** рабочего проверенного пути нет — Deblocking не добавляется в обычное «Изображение», запуск новой пробы из UI удалён. Это вывод о доступном управлении, а не утверждение об отсутствии железа. Возможные дальнейшие работы отдельным этапом: сравнить с уже инициализированным OEM-процессом и реализовать проверенный endpoint в TvServices, затем rc/readback/visual test. Устанавливать библиотеки, менять лицензии или делать фиктивные aliases для этого не предлагается.

Журнал/исходное значение и private recovery-service сохранены из-за фактического RESTORE_PENDING. Только при наличии такого незавершённого результата в оригинальном разделе «Для разработчиков» появляется служебный пункт восстановления. Он показывает сохранённый результат; запись возможна только через отдельное подтверждение восстановления при совпадающем контексте. Пустой/завершённый журнал не создаёт пункта, новых проб этот маршрут не запускает. На устройстве восстановление не выполнялось.

Сборщик tools/collect_hidden_picture_probe.ps1 исправлен: `-IncludePrivateJournal` читает DE/CE-файлы и фильтрованный dmesg через уже доступныйsu; обычный режим собирает фильтрованные logcat/package без изменений. Скрипт не подключает устройство, не запускает пробу/Activity, не очищает логи и не меняет permissions/appops.

## Очистка без потери действующих функций

Удалены наши восемь устаревших Activity из исходников, enum, Manifest и соответствующие дублирующие фрагменты:

- HardwareStatusSettingsActivity — экран «Состояние оборудования» и его секундный опрос;
- HdmiOneStatusActivity/HdmiTwoStatusActivity — дубли статусов уже существующих строк HDMI;
- BluetoothDevicesSettingsActivity/RemoteSettingsActivity — прежние промежуточные меню, управление теперь в основной Bluetooth-странице и оригинальном редакторе устройства;
- SoundDelaySettingsActivity — задержка уже встроена в «Звук»;
- MemcSettingsActivity — MEMC уже встроен в «Изображение»;
- DeviceAboutSettingsActivity — используется оригинальный AboutFragment с существующей температурой CPU.

Также удалены неиспользуемое второе главное меню ModMainSettingsActivity/NativeRootFragment и остаточный AISR hook. Корень остаётся только оригинальным MainSettings. Девять текущих главных разделов и их порядок не менялись. Exact-packaging проверяет отсутствие удалённых MOD-классов в конечном DEX и отсутствие этих дополнений в Manifest.

Китайские OEM Activity/ресурсы не удаляются списком по языку/названию: их оригинальные callback, сервисы и классы используются собственными контролами, системными Intent и возвратом в штатные специализированные редакторы. STOCK компоненты и DEX проверяются на сохранность. AutoPair/HID reconnect, TimeService, защита, охлаждение, фокус/геометрия и настройки2.46 не изменялись. Это ограниченная доказанная очистка, не заявление «весь неиспользуемый OEM-код полностью удалён».

## Проверки и следующий шаг

Добавлены тесты четырёх списков/уровней, отсутствия автоматических defaults, stale value/source/profile/dialog, UNKNOWN, отказа/частичной записи, production Global adapter, обновления после изменения вне MOD, повторного входа, отсутствия LiveTone/AISR/удалённых классов. Старые тесты удалённых экранов заменены проверками действующих маршрутов; защитные тесты журнала и явного восстановления сохранены.

## Итоговая сборка и воспроизводимые проверки

- Source [07b61cd1c4c95bafaaa799c1000cb179da90c0d9](https://github.com/MAX-TAC/Projector-Soft/commit/07b61cd1c4c95bafaaa799c1000cb179da90c0d9), основной функциональный commit6100c96604650df73bedd1e870b2bfe97950848f.
- [Exact47396571428](https://github.com/MAX-TAC/Projector-Soft/actions/runs/47396571428), job145263742383, attempt1, SUCCESS. [APK artifact15877155581](https://github.com/MAX-TAC/Projector-Soft/actions/runs/47396571428/artifacts/15877155581).
- Пакет `com.android.tv.settings`, versionCode247, MOD2.47; сохранён штатный Manifest versionName1.0.
- APK `TvSettingsPlus-8054-2.47-MAINSETTINGS.apk`, SHA256 `35db5f635e1fecb444dea3a58fbbbcbd6fce37209802bdffaa445c6fda113f81`.
- ZIP SHA256 `e3587f3a3522f6b0884204358cb75b2ca8cef9340408595510f23931d518da35` совпал с GitHub artifact digest.
- STOCK v3 cert `c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8`: cryptographic verify вCI и независимый local DER read PASS.
- [AndroidX47396571553](https://github.com/MAX-TAC/Projector-Soft/actions/runs/47396571553), artifact15873307025:27XML локально пересчитаны,195tests/0failures/0errors/0skipped. Новых processing/cleanup-сценариев10; старые тесты удалённых функций заменены/удалены по изменённому заданию. Семантика журнала, private-process и recovery guards сохранена в тестах.
- Все6checks последнего кода успешны: Exact, AndroidX, source-safety, JVM test, Windows/Linux preflight. Legacyv33/v42 и OEMverify успешно прошли на основном6100c96; затем исправлена только квалификация ListPreference в одном тесте. Первоначальный UI-run не дошёл до исполнения из-за этого пропущенного имени класса; productioncode не менялся.
- Локально4Python route tests,2patch tests, real observer-verifier и PowerShell parser PASS. ExactCI повторил verifier на оригинальном8054TvServices и включил `video-processing-routes.txt` в комплект.
- Готовый APK независимо сравнен с2.46:16DEX без изменений, прежние ресурсы/записиZIP сохранены. Изменились только module classes17, Manifest versionCode/удаление ровно8наших Activity и подпись. Остальные Manifest tag/attrs совпали; STOCKкомпоненты проверены CI отдельно. Удалённые8Activities, запаснойroot и старыйenhance-hook отсутствуют в конечном DEX; com.android/com.mediatek testfixtures не попали вmodule. TIMER_FRAGMENT всё ещё правильный в готовомDEX.
- Воспроизводимые локальные файлы: `TVSettings-8054-document-review/picture-cleanup-247/verify_release.py`, `verify_dex_routes.py`, `release-verification.json`, `androidx-verification.json`, `artifact-metadata.json`, `device-readonly/`. Последний verify_release.py завершился0. Новый APK не устанавливался;2.46/старые kits не изменены. PR2 подтверждён open/Draft/not merged, ветка разработки mod/v41-bt-eq-gamemode; старыйPRнеперенацелен.

Следующий шаг — самостоятельная установка владельцем после завершения проверки2.46. Проверить четыре списка на одном видео с возвратом начальных уровней, отсутствие LiveTone/AISR/Hardware и сохранение действующих MEMC/задержки/управления Bluetooth/About. Программные тесты доказывают запись/чтение и маршрут, а не аппаратный эффект. Deblocking не запускать повторно ради очистки журнала; текущая ошибка и неподтверждённое восстановление сохранены как evidence, а не скрыты.
