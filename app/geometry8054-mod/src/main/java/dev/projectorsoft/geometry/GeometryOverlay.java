package dev.projectorsoft.geometry;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import java.lang.reflect.Method;

/** Presentation only. No key listener, property setter, geometry or motor API. */
public final class GeometryOverlay extends View {
    private static final String TAG="projectorsoft.geometry.overlay";
    private static final String[] MARKERS={"iv_lt_circle","iv_lb_circle","iv_rb_circle","iv_rt_circle"};
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Activity owner;
    private GeometryState state;
    private int selected=-1;
    private final String mode;
    private final Runnable poll=new Runnable() {
        @Override public void run() {
            if(isShown() && hasWindowFocus()) {
                GeometryState latest=readState();
                if(!java.util.Arrays.equals(state==null?null:state.offsets,latest==null?null:latest.offsets)) {
                    state=latest;invalidate();
                }
            }
            postDelayed(this,1000);
        }
    };
    private GeometryOverlay(Activity activity) {
        super(activity);owner=activity;mode=activity.getClass().getSimpleName();
        setTag(TAG);setFocusable(false);setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        paint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
    }
    public static void refresh(Activity activity) {
        try {
            ViewGroup content=activity.findViewById(android.R.id.content);
            if(content==null || content.getChildCount()==0)return;
            View first=content.getChildAt(0);
            if(!(first instanceof ViewGroup))return;
            ViewGroup root=(ViewGroup)first;
            GeometryOverlay overlay=(GeometryOverlay)root.findViewWithTag(TAG);
            if(overlay==null) {
                overlay=new GeometryOverlay(activity);
                // Stock bottom row is only remote-key hints. The Activity still
                // owns all original key handling, including short/long presses.
                for(int i=0;i<root.getChildCount();i++) {
                    View child=root.getChildAt(i);
                    if(child instanceof LinearLayout)child.setVisibility(INVISIBLE);
                }
                View title=activity.findViewById(id(activity,"tv_title"));
                if(title!=null)title.setVisibility(INVISIBLE);
                root.addView(overlay,new ViewGroup.LayoutParams(-1,-1));
            }
            overlay.state=readState();overlay.selected=-1;
            for(int i=0;i<MARKERS.length;i++) {
                View marker=activity.findViewById(id(activity,MARKERS[i]));
                if(marker!=null && marker.getVisibility()==VISIBLE)overlay.selected=i;
            }
            overlay.bringToFront();overlay.invalidate();
        }catch(Exception | LinkageError error) {
            android.util.Log.w("ProjectionCorrection","Readout unavailable",error);
        }
    }
    private static int id(Context context,String name) {
        int value=context.getResources().getIdentifier(name,"id","com.rjpj.tcorrection");
        return value!=0?value:context.getResources().getIdentifier(name,"id",context.getPackageName());
    }
    private static GeometryState readState() {
        try {
            Method get=Class.forName("android.os.SystemProperties").getMethod("get",String.class);
            String[] values=new String[8];
            for(int i=0;i<8;i++)values[i]=(String)get.invoke(null,"persist.rjpj.fourcorner.keystone_"+GeometryState.SUFFIX[i]);
            return GeometryState.parse(values);
        }catch(Exception | LinkageError unavailable){return null;}
    }
    private float dp(float value){return value*getResources().getDisplayMetrics().density;}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();postDelayed(poll,1000);}
    @Override protected void onDetachedFromWindow(){removeCallbacks(poll);super.onDetachedFromWindow();}
    private void label(Canvas canvas,String text,float y,float maxWidth,float size) {
        paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);
        paint.setTypeface(Typeface.create(size>=19?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        paint.setTextSize(dp(size));
        if(paint.measureText(text)>maxWidth)paint.setTextSize(paint.getTextSize()*maxWidth/paint.measureText(text));
        canvas.drawText(text,(getWidth()-paint.measureText(text))/2,y,paint);
    }
    private void plate(Canvas canvas,float top,float bottom,float width) {
        paint.setStyle(Paint.Style.FILL);paint.setColor(0xf22d3036);
        canvas.drawRoundRect(new RectF((getWidth()-width)/2,top,(getWidth()+width)/2,bottom),dp(12),dp(12),paint);
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width=Math.max(dp(120),getWidth()-dp(110));
        String title=mode.equals("FourCornerActivity")?"Четыре угла":
                mode.equals("HVKeystoneActivity")?"Горизонтальная и вертикальная коррекция":"Цифровой зум";
        plate(canvas,dp(8),dp(43),width);label(canvas,title,dp(31),width-dp(20),19);
        String detail=state==null?"X: —   Y: —":mode.equals("FourCornerActivity")?state.corner(selected):state.area();
        String hints=mode.equals("FourCornerActivity")?"Стрелки — сдвиг · OK — угол · MENU — сброс":
                mode.equals("HVKeystoneActivity")?"← → горизонталь · ↑ ↓ вертикаль · MENU — сброс":"↑ ↓ масштаб · MENU — сброс";
        plate(canvas,getHeight()-dp(53),getHeight()-dp(7),width);
        label(canvas,detail,getHeight()-dp(32),width-dp(18),16);
        label(canvas,hints,getHeight()-dp(15),width-dp(18),12);
        if(mode.equals("DigitalZoomActivity") && state!=null) {
            View board=owner.findViewById(id(owner,"iv_bg_center"));
            if(board!=null && board.getWidth()>0) {
                float[] corners=state.outline();Path outline=new Path();
                outline.moveTo(board.getLeft()+board.getWidth()*corners[0],board.getTop()+board.getHeight()*corners[1]);
                for(int i=2;i<8;i+=2)
                    outline.lineTo(board.getLeft()+board.getWidth()*corners[i],board.getTop()+board.getHeight()*corners[i+1]);
                outline.close();
                paint.setColor(0xff1976d2);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));
                canvas.drawPath(outline,paint);
            }
        }
    }
}
