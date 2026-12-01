# TvSettingsPlus 2.40 — watchdog при отсутствии KuSettings

Цель: обеспечить реализованный переход watchdog в TvSettingsPlus для тестового
образа без KuSettings. Protection без persistent — намеренный выбор владельца
для обновления APK; его термологика и аппаратные команды не меняются.

В 2.39 класс замены существовал, но exact Manifest оставлял receiver/service
disabled без boot filter. Дополнительно код допускал только явное отключение,
а не отсутствие KuSettings, и требовал другой работающий сервис пакета
Protection для доказательства видимости. Если TimeService — единственная
служба и она остановлена, это условие не выполняется.

В 2.40 private recovery components enabled; receiver принимает только
BOOT_COMPLETED и MY_PACKAGE_REPLACED. Владение остаётся у включённого KuSettings.
При его отсутствии или явном отключении замена работает только на 8052/8054,
для вызывающего UID1000 и установленного включённого системного TimeService
с тем же UID. PackageManager error/обычный UID/отключённый target не включают её.
Список running services запрашивается без усечения. Уже работающая или
перезапускаемая целевая служба не запускается повторно; сохранены rate limit,
START_STICKY замены и отказ при недоступном snapshot. Watchdog не меняет
screen/sleep settings при boot: прежний dormant вызов отделён от этой задачи.

Основание видимости: AOSP Android13 ActiveServices.getRunningServiceInfoLocked
возвращает работающие службы UID вызывающего даже без глобального доступа;
AppsFilterBase.shouldFilterApplication не фильтрует system app IDs.
Это статический программный контракт, не аппаратная приёмка OEM прошивки.

Тесты production adapter: отсутствующий/включённый/отключённый KuSettings,
обычный UID, отключённый target, восстановление единственной службы пакета,
работающий target, null snapshot, rate limit и запуск после обновления Settings
без записи screen_off_timeout. Exact проверка Manifest требует enabled/private
components и ровно два разрешённых receiver action, исходные OEM узлы сохранены.

Никакие приложения на устройстве не отключаются и не удаляются. Эта сборка не
означает, что можно автоматически удалить KuSettings: его остальные клиенты и
службы, запуск/возврат watchdog и UI проверяются в протоколе первого образа.
TimeService на проекторе ради теста не останавливать. До успешных CI статус
SOURCE_IMPLEMENTED; после сборки — BUILT_UNTESTED.
