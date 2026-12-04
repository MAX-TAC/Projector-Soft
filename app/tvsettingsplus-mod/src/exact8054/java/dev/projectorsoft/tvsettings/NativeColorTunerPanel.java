package dev.projectorsoft.tvsettings;

import android.app.AlertDialog;
import android.content.Context;
import android.database.ContentObserver;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import androidx.preference.SeekBarPreference;
import androidx.preference.SwitchPreference;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Native Android TV sector sliders; writes only observed Settings.Global keys. */
final class NativeColorTunerPanel {
    private final Context context;
    private final ColorTunerState.Backend backend;
    private final Map<String,SeekBarPreference> sliders=new LinkedHashMap<>();
    private final SwitchPreference enable;
    private final java.util.List<PreferenceCategory> groups = new java.util.ArrayList<>();
    private final Preference reset;
    private ColorTunerState.Snapshot displayed;
    private boolean observing;
    private final ContentObserver observer=new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override public void onChange(boolean self){refresh();}
    };
    NativeColorTunerPanel(Context context,PreferenceScreen screen) {this(context,screen,new Provider(context));}
    NativeColorTunerPanel(Context context,PreferenceScreen screen,ColorTunerState.Backend backend) {
        this.context=context;this.backend=backend;
        Preference help=new Preference(context);help.setKey("color_tuner_help");help.setTitle("О цветокоррекции");
        help.setOnPreferenceClickListener(p->{PictureStorageHelp.show(context);return true;});
        help.setSummary("Настройка отдельных цветов в видео. 50 — нейтральное значение. Интерфейс Android не изменяется.");screen.addPreference(help);
        enable=new SwitchPreference(context);enable.setKey(ColorTunerState.ENABLE);enable.setTitle("Цветокоррекция");
        enable.setPersistent(false);enable.setOnPreferenceChangeListener((p,v)->{change(ColorTunerState.ENABLE,Boolean.TRUE.equals(v)?1:0);return false;});screen.addPreference(enable);
        int[] colors={0xffef5350,0xff66bb6a,0xff5c9dff,0xff4dd0e1,0xffd77ee9,0xffffd54f,0xffd7a58d};
        String[] labels={"Оттенок","Насыщенность","Яркость"};
        for(int i=0;i<ColorTunerState.COLORS.length;i++) {
            PreferenceCategory group=new PreferenceCategory(context);group.setKey("color_tuner_"+ColorTunerState.COLORS[i]);
            group.setTitle(ColorTunerState.NAMES[i]);
            groups.add(group);
            GradientDrawable dot=new GradientDrawable();dot.setShape(GradientDrawable.OVAL);dot.setColor(colors[i]);
            int size=(int)(12*context.getResources().getDisplayMetrics().density+0.5f);dot.setSize(size,size);group.setIcon(dot);screen.addPreference(group);
            if(i==6) {Preference note=new Preference(context);note.setSelectable(false);note.setSummary("Влияет на оттенок кожи. Начните с изменения на 1–2 шага.");group.addPreference(note);}
            for(int j=0;j<3;j++) {
                String key=ColorTunerState.key(ColorTunerState.PARAMETERS[j],ColorTunerState.COLORS[i]);
                SeekBarPreference row=new SeekBarPreference(context);row.setKey(key);row.setTitle(labels[j]);row.setPersistent(false);
                row.setMin(0);row.setMax(100);row.setSeekBarIncrement(1);row.setShowSeekBarValue(true);row.setUpdatesContinuously(false);
                row.setOnPreferenceChangeListener((p,v)->{if(v instanceof Integer)change(key,(Integer)v);return false;});
                group.addPreference(row);sliders.put(key,row);
            }
        }
        reset=new Preference(context);reset.setKey("color_tuner_reset");reset.setTitle("Сбросить цветокоррекцию");
        reset.setSummary("Нейтральное значение 50 для всех семи цветов");reset.setOnPreferenceClickListener(p->{confirmReset();return true;});screen.addPreference(reset);
        refresh();
    }
    void start() {
        if(!observing) {
            observing=true;
            for(String key:ColorTunerState.KEYS) observe(key);
            observe(ColorTunerState.ENABLE);
            for(String key:new String[]{PicturePanelState.MODE,PicturePanelState.TEMPERATURE,PicturePanelState.HDR}) observe(key);
        }
        refresh();
    }
    private void observe(String key) {
        try {context.getContentResolver().registerContentObserver(Settings.Global.getUriFor(key),false,observer);}
        catch(RuntimeException e){Log.w("TvSettingsPlusMOD","Color tuner observation unavailable",e);}
    }
    void stop() {
        if(observing) {observing=false;try{context.getContentResolver().unregisterContentObserver(observer);}catch(RuntimeException ignored){}}
    }
    void refresh() {
        displayed=ColorTunerState.read(backend);
        Map<String,String> values=displayed==null ? java.util.Collections.emptyMap() : displayed.values;
        Integer master=ColorTunerState.value(values.get(ColorTunerState.ENABLE),1);
        enable.setChecked(Integer.valueOf(1).equals(master));
        enable.setSummary(master==null?"Выберите состояние":master==1?"Включена":"Выключена");
        boolean visible = !Integer.valueOf(0).equals(master);
        for (PreferenceCategory group : groups) group.setVisible(visible);
        reset.setVisible(visible);
        for(Map.Entry<String,SeekBarPreference> item:sliders.entrySet()) {
            String raw=values.get(item.getKey());Integer value=ColorTunerState.value(raw,100);
            item.getValue().setValue(value==null?50:value);
            item.getValue().setSummary(value!=null?null:raw==null?"По умолчанию: 50":"Выберите значение");
        }
    }
    private void change(String key,int value) {
        ColorTunerState.Write result=ColorTunerState.change(backend,displayed,key,value);
        refresh();
        if(result!=ColorTunerState.Write.SAVED) Toast.makeText(context,
                result==ColorTunerState.Write.STALE?"Источник или настройки изменились. Повторите изменение.":"Не удалось подтвердить сохранение. Показано прочитанное значение.",Toast.LENGTH_SHORT).show();
    }
    void confirmReset() {
        final ColorTunerState.Snapshot baseline=ColorTunerState.read(backend);
        AlertDialog dialog=new AlertDialog.Builder(context).setTitle("Сбросить цветокоррекцию?")
                .setMessage("Вернуть оттенок, насыщенность и яркость всех семи цветов к нейтральному значению 50?")
                .setNegativeButton(android.R.string.cancel,null).setPositiveButton("Сбросить",(d,w)->{
                    ColorTunerState.Reset result=ColorTunerState.reset(backend,baseline);refresh();
                    Toast.makeText(context,result.complete?"Сохранены нейтральные значения всех семи цветов":"Сброс выполнен частично: "+result.confirmed+" из 21. Проверьте значения.",Toast.LENGTH_LONG).show();
                }).create();
        dialog.show();NativeCardTheme.styleDialog(dialog);
    }
    static final class Provider implements ColorTunerState.Backend {
        final Context context;
        final java.util.function.Supplier<String> input;
        Provider(Context context){this(context,NativePicturePanel::readActiveInput);}
        Provider(Context context,java.util.function.Supplier<String> input){this.context=context;this.input=input;}
        public String context() {
            if(!"8054".equals(OemHdmiPortInfo.machineId())) return null;
            String source=input.get();
            Map<String,Integer> state=PicturePanelState.read(k->OemPictureState.readStored(context,k));
            return Objects.equals(source,input.get())?PictureEditContext.identify(source,state):null;
        }
        public String read(String key){return Settings.Global.getString(context.getContentResolver(),key);}
        public boolean write(String key,int value){return Settings.Global.putInt(context.getContentResolver(),key,value);}
    }
}
