package dev.projectorsoft.tvsettings;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import java.util.Map;

/** Diagnostic action, not an unconfirmed picture toggle. Opening a page never starts it. */
final class HiddenPictureProbeUi {
    static final String ROW = "projectorsoft_deblocking_probe";
    static void install(Context context, PreferenceScreen screen) {
        if (!"8054".equals(OemHdmiPortInfo.machineId())) return;
        Preference row = new Preference(context);
        row.setKey(ROW); row.setTitle("Проверка обработки видео"); row.setOrder(900);
        row.setOnPreferenceClickListener(item -> { open(context, row); return true; });
        screen.addPreference(row); refresh(context, screen);
    }
    static void refresh(Context context, PreferenceScreen screen) {
        Preference row = screen.findPreference(ROW);
        if (row == null) return;
        try {
            Map<String, String> result = new HiddenPictureProbeStore(context).display();
            row.setSummary(summary(result));
        } catch (Exception unavailable) { row.setSummary("Не удалось прочитать результат проверки"); }
    }
    static String summary(Map<String, String> result) {
        if (result.isEmpty()) return "Однократная проверка Deblocking — только по вашему запуску";
        if ("RUNNING".equals(result.get("state"))) return "Выполняется проверка Deblocking";
        if ("true".equals(result.get("transportConfirmed")))
            return "Управление подтверждено; влияние на картинку ещё нужно проверить";
        if ("NOT_SUPPORTED".equals(result.get("state"))) return "API сообщил, что Deblocking недоступен";
        if ("RESTORE_PENDING".equals(result.get("state")) || "TIMEOUT".equals(result.get("state"))
                || "STARTED".equals(result.get("state")))
            return "Проверка прервана — требуется проверить исходное значение";
        return "Результат проверки сохранён; управление пока не подтверждено";
    }
    private static void open(Context context, Preference row) {
        try {
            Map<String, String> result = new HiddenPictureProbeStore(context).display();
            if (!result.isEmpty()) {
                android.util.Log.i("TvSettingsPlusMOD", "DEBLOCKING " + new org.json.JSONObject(result));
                new AlertDialog.Builder(context).setTitle("Результат проверки Deblocking")
                        .setMessage(summary(result) + "\n\nПовторного запуска не будет. Подробный результат записан в журнал диагностики.")
                        .setPositiveButton("Закрыть", null).show(); return;
            }
            new AlertDialog.Builder(context).setTitle("Однократная проверка Deblocking")
                    .setMessage("Проверка временно изменит подавление блочности видео и попытается вернуть исходное значение. "
                            + "Проводите её после окончания просмотра. Если источник или профиль изменится, автоматический возврат остановится. Продолжить?")
                    .setNegativeButton("Отмена", null)
                    .setPositiveButton("Выполнить проверку", (dialog, which) -> {
                        try {
                            context.startService(new Intent(context, HiddenPictureProbeService.class).setAction(HiddenPictureProbeService.ACTION));
                            row.setSummary("Запрошена проверка Deblocking");
                        } catch (RuntimeException refused) {
                            Toast.makeText(context, "Не удалось запустить проверку", Toast.LENGTH_LONG).show();
                        }
                    }).show();
        } catch (Exception unreadable) {
            Toast.makeText(context, "Результат недоступен. Повторная проверка не запущена", Toast.LENGTH_LONG).show();
        }
    }
}
