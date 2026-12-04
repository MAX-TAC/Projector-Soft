package dev.projectorsoft.tvsettings;

import android.app.AlertDialog;
import android.content.Context;
import android.provider.Settings;
import androidx.preference.PreferenceGroup;
import androidx.preference.SwitchPreference;

/** Preserves OEM eARC driver + CEC + inverted Settings.Global write. */
final class NativeEarcPreference extends SwitchPreference {
    static final String UI_KEY="projectorsoft_earc_auto";
    private final EarcState.Backend backend;
    private EarcState.Snapshot displayed;
    NativeEarcPreference(Context context,EarcState.Backend backend) {
        super(context);this.backend=backend;setKey(UI_KEY);setTitle("HDMI eARC");setOrder(420);setPersistent(false);
        setOnPreferenceChangeListener((p,v)->{request(Boolean.TRUE.equals(v),false,displayed);return false;});refresh();
    }
    static void install(Context context,PreferenceGroup group) {
        if(!"8054".equals(OemHdmiPortInfo.machineId()))return;
        group.addPreference(new NativeEarcPreference(context,new Provider(context)));
    }
    private void request(boolean value,boolean consent,EarcState.Snapshot baseline) {
        EarcState.Result result=EarcState.change(backend,baseline,value,consent);
        if(result==EarcState.Result.CONFIRM_CEC) {
            AlertDialog dialog=new AlertDialog.Builder(getContext()).setTitle("Включить eARC?")
                    .setMessage("Для автоматического подключения eARC также будет включён HDMI-CEC.")
                    .setNegativeButton(android.R.string.cancel,null)
                    .setPositiveButton("Включить",(d,w)->request(value,true,baseline)).create();
            dialog.show();NativeCardTheme.styleDialog(dialog);return;
        }
        refresh();
        if(result!=EarcState.Result.SAVED)android.widget.Toast.makeText(getContext(),
                result==EarcState.Result.STALE?"Настройки HDMI изменились. Повторите выбор.":"Изменение eARC не подтверждено. Проверьте текущее состояние.",android.widget.Toast.LENGTH_LONG).show();
    }
    void refresh() {
        try {displayed=backend.read();}catch(RuntimeException error){displayed=null;}
        Integer mode=displayed==null?null:displayed.mode;
        setChecked(Integer.valueOf(0).equals(mode));
        setSummary((mode==null || (mode!=0 && mode!=1))?"Состояние не прочитано":mode==0?"Автоматическое согласование eARC с совместимым ресивером":"eARC выключен; обычный ARC настраивается отдельно");
    }
    static final class Provider implements EarcState.Backend {
        final Context context;
        Provider(Context context){this.context=context;}
        private Integer value(String key){try{return Integer.valueOf(Settings.Global.getString(context.getContentResolver(),key));}catch(RuntimeException error){return null;}}
        private Integer cec() {
            try {
                Class<?> type=Class.forName("com.mediatek.support.androidversioncompatiblelib.CompatibleApis");
                Object actual=type.getMethod("isHdmiCecControlEnabled").invoke(type.getConstructor(Context.class).newInstance(context));
                return actual instanceof Boolean?((Boolean)actual?1:0):null;
            }catch(Exception | LinkageError unavailable){return null;}
        }
        public EarcState.Snapshot read(){return new EarcState.Snapshot(value(EarcState.KEY),cec());}
        public int setDriver(boolean enabled)throws Exception {
            Class<?> type=Class.forName("com.mediatek.twoworlds.tv.MtkTvCecAnBase");
            return (Integer)type.getMethod("setEarcEnable",boolean.class).invoke(type.getConstructor().newInstance(),enabled);
        }
        public void enableCec()throws Exception {
            Class<?> type=Class.forName("com.mediatek.support.androidversioncompatiblelib.CompatibleApis");
            type.getMethod("setHdmiCecControlEnabled",boolean.class).invoke(type.getConstructor(Context.class).newInstance(context),true);
        }
        public boolean store(int mode){return Settings.Global.putInt(context.getContentResolver(),EarcState.KEY,mode);}
    }
}
