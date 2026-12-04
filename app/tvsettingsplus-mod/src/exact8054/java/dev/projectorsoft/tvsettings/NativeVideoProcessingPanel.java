package dev.projectorsoft.tvsettings;

import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import androidx.preference.ListPreference;
import androidx.preference.PreferenceGroup;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Four exact TvServices observer routes. No guessed config keys or automatic defaults. */
final class NativeVideoProcessingPanel {
    static final String[] KEYS={"tv_picture_advance_video_dnr","tv_picture_advance_video_mpeg_nr",
            "tv_picture_video_local_contrast_control","tv_picture_video_adaptive_luma_control"};
    static final String[] TITLES={"Шумоподавление (DNR)","Подавление MPEG-артефактов","Локальный контраст","Адаптивная яркость"};
    static final String[] LEVELS={"Выкл","Низкий","Средний","Высокий"};
    interface Backend {String read(String key);String context();boolean write(String key,int value);}
    static final class Snapshot {
        final String context,value;
        Snapshot(String context,String value){this.context=context;this.value=value;}
        boolean same(Snapshot other){return other!=null && context!=null && !context.trim().isEmpty() && !"UNKNOWN".equals(context) && Objects.equals(context,other.context) && Objects.equals(value,other.value);}
    }
    private final Context context;private final Backend backend;
    private final Map<String,ListPreference> rows=new LinkedHashMap<>();
    private final Map<String,Snapshot> displayed=new LinkedHashMap<>(),dialogs=new LinkedHashMap<>();
    private boolean observing;
    private final ContentObserver observer=new ContentObserver(new Handler(Looper.getMainLooper())){
        @Override public void onChange(boolean self){refresh();}
    };
    NativeVideoProcessingPanel(Context context,PreferenceGroup group){this(context,group,new Provider(context));}
    NativeVideoProcessingPanel(Context context,PreferenceGroup group,Backend backend){
        this.context=context;this.backend=backend;
        for(int i=0;i<KEYS.length;i++){
            final String key=KEYS[i];
            // Re-entry must reuse the existing row rather than duplicate the same control.
            if(group.findPreference(key)!=null)continue;
            ListPreference row=new ListPreference(context);row.setKey(key);row.setTitle(TITLES[i]);row.setDialogTitle(TITLES[i]);
            row.setOrder(230+i);row.setPersistent(false);row.setEntries(LEVELS);row.setEntryValues(new String[]{"0","1","2","3"});
            row.setOnPreferenceClickListener(p->{dialogs.put(key,snapshot(key));return false;});
            row.setOnPreferenceChangeListener((p,value)->{change(key,value);return false;});
            group.addPreference(row);rows.put(key,row);
        }
        refresh();
    }
    private Snapshot snapshot(String key){
        try{String before=backend.context(),raw=backend.read(key);return Objects.equals(before,backend.context())?new Snapshot(before,raw):null;}
        catch(RuntimeException failure){return null;}
    }
    void refresh(){
        Map<String,String> values=new LinkedHashMap<>();String source=null;
        try {
            source=backend.context();for(String key:rows.keySet())values.put(key,backend.read(key));
            if(!Objects.equals(source,backend.context()))source=null;
        }catch(RuntimeException unavailable){source=null;}
        for(Map.Entry<String,ListPreference> item:rows.entrySet()){
            Snapshot now=new Snapshot(source,values.get(item.getKey()));displayed.put(item.getKey(),now);
            ListPreference row=item.getValue();row.setValue(now.value);
            row.setSummary(row.getEntry()==null?"Выберите уровень":row.getEntry());
        }
    }

    private void change(String key,Object input){
        if(!(input instanceof String) || !((String)input).matches("[0-3]"))return;
        Snapshot before=dialogs.containsKey(key)?dialogs.remove(key):displayed.get(key);
        boolean saved=false;
        try{
            if(before!=null && before.same(snapshot(key))){
                saved=backend.write(key,Integer.parseInt((String)input));
                Snapshot after=snapshot(key);
                saved=saved && after!=null && Objects.equals(before.context,after.context) && Objects.equals(input,after.value);
            }
        }catch(RuntimeException refused){saved=false;}
        refresh();
        if(!saved)android.widget.Toast.makeText(context,"Источник или значение изменились, либо сохранение не подтверждено. Показано прочитанное значение.",android.widget.Toast.LENGTH_LONG).show();
    }
    void start(){
        if(!observing){observing=true;
            for(String key:KEYS)observe(key);
            for(String key:new String[]{PicturePanelState.MODE,PicturePanelState.TEMPERATURE,PicturePanelState.HDR})observe(key);
        }refresh();
    }
    private void observe(String key){try{context.getContentResolver().registerContentObserver(Settings.Global.getUriFor(key),false,observer);}catch(RuntimeException error){android.util.Log.w("TvSettingsPlusMOD","Video processing observation unavailable",error);}}
    void stop(){if(observing){observing=false;try{context.getContentResolver().unregisterContentObserver(observer);}catch(RuntimeException ignored){}}}
    static final class Provider implements Backend {
        final Context context;final java.util.function.Supplier<String> input;
        Provider(Context context){this(context,NativePicturePanel::readActiveInput);}
        Provider(Context context,java.util.function.Supplier<String> input){this.context=context;this.input=input;}
        public String context(){
            if(!"8054".equals(OemHdmiPortInfo.machineId()))return null;
            String source=input.get();Map<String,Integer> state=PicturePanelState.read(k->OemPictureState.readStored(context,k));
            return Objects.equals(source,input.get())?PictureEditContext.identify(source,state):null;
        }
        public String read(String key){return Settings.Global.getString(context.getContentResolver(),key);}
        public boolean write(String key,int value){return Settings.Global.putInt(context.getContentResolver(),key,value);}
    }
}
