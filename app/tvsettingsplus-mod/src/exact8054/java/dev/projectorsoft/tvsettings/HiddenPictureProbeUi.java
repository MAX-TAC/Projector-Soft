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
    static void installRecovery(Context context, androidx.preference.PreferenceGroup screen) {
        if(!"8054".equals(OemHdmiPortInfo.machineId()))return;
        Preference existing=screen.findPreference(ROW);
        try {
            Map<String,String> saved=new HiddenPictureProbeStore(context).display();
            if(!HiddenPictureProbe.canRecover(saved)) {if(existing!=null)existing.setVisible(false);return;}
            if(existing!=null){existing.setVisible(true);return;}
            Preference row=new Preference(context);row.setKey(ROW);row.setTitle("Восстановление после пробы Deblocking");row.setOrder(9999);
            row.setSummary("Сохранён исходный параметр прерванной проверки");
            row.setOnPreferenceClickListener(item->{open(context,row);return true;});screen.addPreference(row);
        }catch(Exception unavailable){android.util.Log.w("TvSettingsPlusMOD","Deblocking recovery journal unavailable",unavailable);}
    }
    static String summary(Map<String, String> result) {
        if (result.isEmpty()) return "Нет сохранённого результата Deblocking";
        if ("RUNNING".equals(result.get("state"))) return "Выполняется проверка Deblocking";
        if ("true".equals(result.get("transportConfirmed")))
            return "Управление подтверждено; влияние на картинку ещё нужно проверить";
        if ("NOT_SUPPORTED".equals(result.get("state"))) return "API сообщил, что Deblocking недоступен";
        if ("RECOVERED".equals(result.get("state"))) return "Исходное значение прочитано обратно; проба не повторялась";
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
                AlertDialog.Builder builder = new AlertDialog.Builder(context).setTitle("Результат проверки Deblocking")
                        .setMessage(summary(result) + "\n\nПовторного запуска не будет. Подробный результат записан в журнал диагностики.")
                        .setPositiveButton("Закрыть", null);
                if (HiddenPictureProbe.canRecover(result)) builder.setNeutralButton("Вернуть исходное значение", (dialog, which) ->
                        new AlertDialog.Builder(context).setTitle("Возврат Deblocking")
                                .setMessage("Будет возвращено только исходное значение Deblocking, если источник и профиль совпадают с сохранёнными. Продолжить?")
                                .setNegativeButton("Отмена", null)
                                .setPositiveButton("Вернуть", (item, button) -> start(context, row, HiddenPictureProbeService.RESTORE)).show());
                builder.show(); return;
            }
            Toast.makeText(context,"Сохранённого результата нет. Новая проба не запускается",Toast.LENGTH_SHORT).show();
        } catch (Exception unreadable) {
            Toast.makeText(context, "Результат недоступен. Повторная проверка не запущена", Toast.LENGTH_LONG).show();
        }
    }
    private static void start(Context context, Preference row, String action) {
        try {
            context.startService(new Intent(context, HiddenPictureProbeService.class).setAction(action));
            row.setSummary("Запрошено восстановление Deblocking");
        } catch (RuntimeException refused) {
            Toast.makeText(context, "Не удалось запустить проверку", Toast.LENGTH_LONG).show();
        }
    }
}
