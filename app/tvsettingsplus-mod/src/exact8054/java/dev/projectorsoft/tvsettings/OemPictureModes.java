package dev.projectorsoft.tvsettings;

import android.content.Context;
import java.util.Map;

/** Exact PictureModeFragment.getEntriesValue: HDR User is family minimum, not always zero. */
final class OemPictureModes {
    interface Reader {
        int range(String config) throws Exception;
        String[] labels(String key) throws Exception;
        String[][] base() throws Exception;
    }
    static final class Catalog {
        final String[][] table;
        final Integer user;
        Catalog(String[][] table, Integer user) { this.table = table; this.user = user; }
    }
    private static final String[][] HDR = {
        {"picture_mode_hlg", "g_video__vid_pic_hlg_min_max"},
        {"picture_mode_hdr10plus", "g_video__vid_pic_hdr10plus_min_max"},
        {"picture_mode_hdr10", "g_video__vid_pic_hdr10_min_max"}
    };
    static Catalog resolve(Integer current, Reader reader) throws Exception {
        if (current != null && current > 0) {
            for (String[] family : HDR) {
                int packed = reader.range(family[1]);
                int min = (short)(packed & 0xffff), max = (short)(packed >>> 16);
                if (min <= 0 || max < min || current < min || current > max) continue;
                String[] labels = reader.labels(family[0]);
                if (labels == null || labels.length == 0 || labels.length > (long)max-min+1) return new Catalog(null,null);
                String[][] table = new String[][]{labels.clone(),new String[labels.length]};
                for(int i=0;i<labels.length;i++) table[1][i]=String.valueOf(min+i);
                return new Catalog(OemCustomerOptions.valid(table) ? table : null, min);
            }
        }
        return new Catalog(reader.base(),0);
    }
    static String displayName(String raw) {
        return raw == null ? null : raw.replaceAll("(?i)\\s*\\(HDR10(?:Plus|\\+)?\\)\\s*", " ").trim();
    }
    static Catalog read(Context context, Integer current) throws Exception {
        return resolve(current,new Reader() {
            Object config; Class<?> type;
            @Override public int range(String key) throws Exception {
                if(config==null) {
                    type=Class.forName("com.mediatek.twoworlds.tv.MtkTvConfig",true,context.getClassLoader());
                    config=type.getMethod("getInstance").invoke(null);
                }
                return (Integer)type.getMethod("getMinMaxConfigValue",String.class).invoke(config,key);
            }
            @Override public String[] labels(String key) throws Exception {
                int[] ids=OemCustomerOptions.resourceIds(context,key);
                return ids==null || ids.length==0 ? null : context.getResources().getStringArray(ids[0]);
            }
            @Override public String[][] base() throws Exception { return OemCustomerOptions.forKey(context,PicturePanelState.MODE); }
        });
    }
    static final class Options implements NativePicturePanel.OptionsSource {
        final Context context;
        final Reader reader;
        Catalog cached;
        Integer mode;
        Options(Context context) {this(context,null);}
        Options(Context context, Reader reader) {this.context=context;this.reader=reader;}
        private Catalog catalog() throws Exception {
            Map<String,Integer> state=PicturePanelState.read(k->OemPictureState.readStored(context,k));
            Integer current=state==null ? null : state.get(PicturePanelState.MODE);
            if(cached==null || !java.util.Objects.equals(mode,current)) {
                mode=current;cached=reader==null ? read(context,current) : resolve(current,reader);
            }
            return cached;
        }
        @Override public void invalidate() {cached=null;}
        @Override public Integer userMode() throws Exception {return catalog().user;}
        @Override public String[][] options(String key) throws Exception {
            if(PicturePanelState.MODE.equals(key)) return catalog().table;
            return NativePicturePanel.stockOptions(context,key);
        }
    }
}
