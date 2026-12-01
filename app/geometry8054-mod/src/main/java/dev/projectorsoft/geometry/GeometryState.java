package dev.projectorsoft.geometry;

/** Read-only representation of the OEM 1920x1080 coordinate space, not panel pixels. */
public final class GeometryState {
    public static final String[] SUFFIX={"ltx","lty","lbx","lby","rbx","rby","rtx","rty"};
    public static final String[] CORNERS={"Левый верхний","Левый нижний","Правый нижний","Правый верхний"};
    public final int[] offsets;
    private GeometryState(int[] values){offsets=values;}
    public static GeometryState parse(String[] raw) {
        if(raw==null || raw.length!=8)return null;
        int[] values=new int[8];
        try {
            for(int i=0;i<8;i++) {
                values[i]=Integer.parseInt(raw[i]);
                if(values[i]<0 || values[i]>(i%2==0?480:270))return null;
            }
        }catch(RuntimeException invalid){return null;}
        return new GeometryState(values);
    }
    public float widthPercent(){return 100f*(1f-(offsets[0]+offsets[2]+offsets[4]+offsets[6])/3840f);}
    public float heightPercent(){return 100f*(1f-(offsets[1]+offsets[3]+offsets[5]+offsets[7])/2160f);}
    public String corner(int index) {
        if(index<0 || index>3)return "Выберите угол кнопкой OK";
        return CORNERS[index]+"   X: "+offsets[index*2]+"   Y: "+offsets[index*2+1];
    }
    public String area(){return String.format(java.util.Locale.ROOT,"Область: %.1f%% × %.1f%%",widthPercent(),heightPercent());}
    /** LT, LB, RB, RT in the same logical frame used by the OEM SDK callback. */
    public float[] outline() {
        return new float[]{offsets[0]/1920f,offsets[1]/1080f,
                offsets[2]/1920f,1f-offsets[3]/1080f,
                1f-offsets[4]/1920f,1f-offsets[5]/1080f,
                1f-offsets[6]/1920f,offsets[7]/1080f};
    }
}
