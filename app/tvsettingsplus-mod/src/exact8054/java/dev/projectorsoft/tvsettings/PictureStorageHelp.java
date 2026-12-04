package dev.projectorsoft.tvsettings;

import android.app.AlertDialog;
import android.content.Context;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;

/** Explains established scope without inventing shared banks for unverified settings. */
final class PictureStorageHelp {
    static final String KEY="projectorsoft_picture_storage_help";
    static void install(Context context,PreferenceGroup group) {
        Preference row=new Preference(context);row.setKey(KEY);row.setOrder(10000);
        row.setTitle("Профили и сохранение настроек");
        row.setSummary("Что настраивается отдельно для HDR и SDR");
        row.setOnPreferenceClickListener(p->{show(context);return true;});group.addPreference(row);
    }
    static void show(Context context) {
        AlertDialog dialog=new AlertDialog.Builder(context).setTitle("Как сохраняются настройки")
                .setMessage("РАЗДЕЛЬНЫЕ ПРОФИЛИ\nSDR и HDR используют разные профили изображения. Яркость, контраст, насыщенность, резкость, оттенок и гамма показаны для текущего профиля. Настраивайте каждый тип видео отдельно.\n\n"
                        +"ЦВЕТОВАЯ ТЕМПЕРАТУРА\nЕё профиль выбирается отдельно от режима изображения. Регулировки RGB доступны в её «Пользовательском» профиле. Это не означает, что RGB гарантированно общие для всех входов.\n\n"
                        +"ОБЩАЯ НАСТРОЙКА ANDROID\nПравило «Использовать частоту кадров контента» сохраняется для пользователя Android, а не для каждого профиля HDR/SDR. Плеер должен поддерживать смену частоты.\n\n"
                        +"ЕЩЁ УТОЧНЯЕТСЯ\nДля цветокоррекции семи цветов, MEMC, шумоподавления, локального контраста и адаптивной яркости разделение памяти по HDR/SDR и HDMI пока полностью не установлено. Они не помечены как общие.\n\n"
                        +"При смене видео или HDMI проверьте активный профиль. Приложение не копирует значения между профилями автоматически.")
                .setPositiveButton("Понятно",null).create();dialog.show();NativeCardTheme.styleDialog(dialog);
    }
}
