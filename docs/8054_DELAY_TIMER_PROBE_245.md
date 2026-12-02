# 2.45 — задержка звука, маршрут таймера и доступ к пробе Deblocking

Статус: **BUILT_UNTESTED**. Основание: замечания владельца к установленной2.44. Никаких ADB/установок/настроек на проекторе агентом.

## Задержка цифрового выхода

Причина: обычный SeekBarPreference показывал сырой tick справа, а OemSoundDelayPanel дополнительно записывал физическое значение в ms в summary. Это два различных числа: nativeшаг10ms, при ненулевомминимуме дополнительносмещение minMs.

Теперь NativeSoundDelayPreference подавляет штатный raw tick formatter. Единственный readout показывает фактически прочитанные миллисекунды слева от SeekBar в одном LinearLayout, оба вертикально центрированы. В нормальном состоянии summary пуст. В summary остаются только реальные ошибки/ожидание, без второго численного значения. При неизвестном значении —«—мс», без подстановки нуля. Backend/границы/шаг10ms/источникзвука/stale/readback/asyncприёмка не менялись. На exact8054 одинаковый вид у speaker и S/PDIF; legacyсборки сохраняют совместимый исходный widget при отсутствии nativeкласса.

Добавлен тест настоящего OemSoundDelayPanel с mock nativebackend: min100ms/stored130ms/rawtick3, изменениеtick4→140ms, одна подпись«140мс»слева от полоски, одинаковая высота, скрытыйsummary, rebind, отказзаписи с сохранением фактического130ms. Проверка структуры и измеренных координат реальныхAndroidXView, программноеPNG delay-245.png. Это не фото проектора и не аппаратное измерение задержки.

## Таймер выключения

Подтверждён реальный дефект генератора find_8054_user_routes.py: поле TIMER_FRAGMENT выбиралось только среди старого switchofftimerпакета. На exact8054 этого класса нет; поле оставалосьпустым, хотя originalTimerSetActivity→partnercustomizer.timer.TimerFragment был успешно доказан отдельно. installSwitchOffTimer поэтому возвращался к старойCommonActivity. Предыдущий тест на отдельномinstallTimerFragment не проверялпередачуданных генератором, это был пробелпроверок2.43/2.44.

Теперь после доказанного no-argumentsконтракта TimerSetActivity генератор выбирает именно partnercustomizer.timer.TimerFragment. OemStockUserSettings открывает его как Fragment в действующемMainSettings; оригинальнаялогикарасписания,системныеключи, подтверждения/запускислужб и callback сохранены без переписывания. Новый end-to-endPythonтест генерирует настоящийJavaфайл наfixtureбезlegacyпакета и проверяет непустое правильное поле; при аргументахне0 маршрут не угадывается. В ExactCI дополнительно grep проверяет TIMER_FRAGMENT в реально сгенерированном наоригинале Java. Сам файл включёнвартефакт.

Вложенный выбор часов по-прежнему использует штатный TimePickerActivity/PickerDialogFragment и его собственные подтверждения; этот этап исправляет входной экран таймера в MainSettings. Не заявлять, что все вложенные окна полностью заменены: PickerDialogFragment вызывает Activity.finish, его нельзя бездумно вставитьвглавныйMainSettings. Для отдельной дальнейшейстилизации нужно сохранить этот lifecycle, время и callbacks. Наустройстве новый маршрут ещё не принимался.

## Где Deblocking

В2.42–2.44 реализована одноразовая проба (HiddenPictureProbeUi/Service), а не обычный switch. Она сохранена в2.44, понижатьверсию до2.42 не нужно. Действие находилосьвNativeSections.Hardware, но из обычногоSystemоткрывалсяoriginalAboutFragment; ссылка изcustomAboutнеиспользовалась. Обычныйпользовательнеимелвидимогопереходакпробе. Это исправлено.

Новый доступ с пульта: **Настройки → Настройки системы → Состояние оборудования → Проверка обработки видео**. Открытие страницы ничего не запускает; нуженявныйвыбордействия и подтверждение«Выполнить проверку». Никакогоauto-init/RPC/settingswriteприоткрытии/обновленииAPK. DiagnosticServiceостаётсяprivate/exported=false/отдельныйprocess; одноразовыйжурнал,контекст,возвратисходного и отдельнаяrecoveryactionсохранены. Новаянавигациятестируетсябеззапускаслужбы.

Обычный Deblockingswitch будет отдельнымшагомпосле фактическогоуспешногоSDKрезультата0/get/range/set/readbackиотдельнойвизуальнойпроверки. CFGR_CANT_INIT(-1) не равенNOT_SUPPORT(-4), результатJavaобёрткиневыдаватьзанативныйrc. Владелецпока непередалрезультатпробы; агентеёнеисполнял. Полнаяинструкция/ограничения в [отчёте242](8054_HIDDEN_PICTURE_PROBE_242.md).

Для владельца после установки2.45: проверитьодинmsreadout и правильныйвидвходнойстраницытаймера. Пробу выполнять отдельно на стабильном1080pвидео после фильма, не меняяисточник/профиль, сявнымподтверждением. Передизменениемзадержки записать исходноезначение и вернутьегос пульта. Новогосброса/автоматическогоreplayнет; комплекты242–244неизменены.

## Подтверждённый выпуск

Исходный коммит [82993f3](https://github.com/MAX-TAC/Projector-Soft/commit/82993f3059ed12aae41a6ca71069c560103c70d7).
[Exact46980655471](https://github.com/MAX-TAC/Projector-Soft/actions/runs/46980655471) attempt2/job143823782741 — success. Attempt1 остановился на MavenHTTP429 при разрешенииclasspath, код не менялся; повторен только failedjob. [AndroidX46980655423](https://github.com/MAX-TAC/Projector-Soft/actions/runs/46980655423) success: скачаны23XML, **175tests/0failures/0errors/0skipped**. Pythonгенератор4testsPASS. Source-safety46980655689/Windows+Linux/OEM46980655505/legacyv33/v42 — success; все9check-runs исходного коммита зелёные.

[Подписанный APK artifact15661385436](https://github.com/MAX-TAC/Projector-Soft/actions/runs/46980655471/artifacts/15661385436), versionCode245 / MOD2.45 / исходныйOEMversionName1.0.
APK SHA256: `89986d30d254f90de7a9912914374c4bb111327d260d964ac9c93a594b605d72`.
ZIP SHA256: `34155843a78e0def4ffc9b25ad40ec162860aab1a26e327b6d11f1ed99bf97c3`.
Подпись v3 STOCK `c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8` проверена вCI; сертификат v3 независимо извлечён из скачанногоAPK и совпал.

Локальная независимая проверка не ограничилась поиском DEXстрок: декодированы encodedstaticvalues класса Exact8054UserRoutes из classes17.dex. В исходном APK2.44 TIMER_FRAGMENT="", в2.45 — `com.android.tv.settings.partnercustomizer.timer.TimerFragment`. Совпало и с actualgeneratedJavaизартефакта. NativeSoundDelayPreference реально включён вmoduleDEX, тестовыеOEMfixtures не попали. Source/SHA256SUMS/AXML245/ZIPdigest совпали. ВCI originalMainSettings/stockManifest/компоненты/15stockDEX/resources/expectedclasses13diff PASS; локально16DEXвключаяранееpatchedclasses13 идентичны2.44, изменёнтолькомoduleclasses17иManifestversion(+подпись). ProbeService по-прежнему private/exported=false/:hidden_picture_probe.

Изображение delay-245.png осмотрено: один«130мс»слеваотполоски/наоднойвысоте/безsummary-дубля. Это программный снимок настоящихViewsсmockbackend, не фото проектора. Входнойтаймер/новаянавигациятребуютприёмкивладельцем; вложенныйTimePickerсохранёнкаквыше. Установок/ADB/пробыагентом0. PR2open/Draftсохранён, mergeнет. Комплекты242–244неизменены.
