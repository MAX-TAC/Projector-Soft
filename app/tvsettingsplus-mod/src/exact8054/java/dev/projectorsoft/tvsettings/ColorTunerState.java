package dev.projectorsoft.tvsettings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Only the OEM's 21 sector values and its independent master switch. No factory data. */
final class ColorTunerState {
    static final String ENABLE="tv_picture_color_tune_enable";
    static final String[] COLORS={"red","green","blue","cvan","megenta","yellow","flesh_tone"};
    static final String[] NAMES={"Красный","Зелёный","Синий","Голубой","Пурпурный","Жёлтый","Телесный / Кожа"};
    static final String[] PARAMETERS={"hue","saturation","brightness"};
    static final List<String> KEYS;
    static {
        List<String> keys=new ArrayList<>();
        for(String color:COLORS) for(String parameter:PARAMETERS) keys.add(key(parameter,color));
        KEYS=Collections.unmodifiableList(keys);
    }
    static String key(String parameter,String color){return "tv_picture_color_tune_"+parameter+"_"+color;}
    interface Backend {
        String context();
        String read(String key);
        boolean write(String key,int value);
    }
    static final class Snapshot {
        final String context;
        final Map<String,String> values;
        Snapshot(String context,Map<String,String> values) {
            this.context=context;this.values=Collections.unmodifiableMap(new LinkedHashMap<>(values));
        }
        boolean same(Snapshot other) {
            return context!=null && !context.trim().isEmpty() && !"UNKNOWN".equalsIgnoreCase(context) && other!=null && context.equals(other.context) && values.equals(other.values);
        }
    }
    enum Write { SAVED, STALE, UNCONFIRMED, INVALID }
    static Snapshot read(Backend backend) {
        try {
            String context=backend.context();
            Map<String,String> values=new LinkedHashMap<>();
            for(String key:KEYS) values.put(key,backend.read(key));
            values.put(ENABLE,backend.read(ENABLE));
            if(!Objects.equals(context,backend.context())) return null;
            return new Snapshot(context,values);
        } catch(RuntimeException unavailable) {return null;}
    }
    static Integer value(String raw,int max) {
        try {int value=Integer.parseInt(raw);return value>=0 && value<=max ? value : null;}
        catch(RuntimeException invalid) {return null;}
    }
    static Write change(Backend backend,Snapshot shown,String key,int requested) {
        if((!KEYS.contains(key) && !ENABLE.equals(key)) || requested<0 || requested>(ENABLE.equals(key)?1:100)) return Write.INVALID;
        if(shown==null || !shown.same(read(backend))) return Write.STALE;
        boolean accepted;
        try {accepted=backend.write(key,requested);}
        catch(RuntimeException error) {accepted=false;}
        Snapshot after=read(backend);
        if(!accepted || after==null || !Objects.equals(shown.context,after.context)
                || !String.valueOf(requested).equals(after.values.get(key))) return Write.UNCONFIRMED;
        // Other parameters changing concurrently also invalidates the operation.
        Map<String,String> expected=new LinkedHashMap<>(shown.values);expected.put(key,String.valueOf(requested));
        return expected.equals(after.values) ? Write.SAVED : Write.UNCONFIRMED;
    }
    static final class Reset {
        final int confirmed;
        final boolean complete;
        Reset(int confirmed,boolean complete){this.confirmed=confirmed;this.complete=complete;}
    }
    /** Explicit neutral reset, NOT a restoration of an old profile or a durable backup. */
    static Reset reset(Backend backend,Snapshot baseline) {
        if(baseline==null || !baseline.same(read(backend))) return new Reset(0,false);
        Snapshot expected=baseline;
        int confirmed=0;
        for(String key:KEYS) {
            if(!expected.same(read(backend))) return new Reset(confirmed,false);
            if(!"50".equals(expected.values.get(key)) && change(backend,expected,key,50)!=Write.SAVED)
                return new Reset(confirmed,false);
            Map<String,String> values=new LinkedHashMap<>(expected.values);values.put(key,"50");
            expected=new Snapshot(baseline.context,values);
            if(!expected.same(read(backend))) return new Reset(confirmed,false);
            confirmed++;
        }
        return new Reset(confirmed,expected.same(read(backend)));
    }
}
