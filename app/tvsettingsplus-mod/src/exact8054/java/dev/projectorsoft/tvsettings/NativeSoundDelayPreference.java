package dev.projectorsoft.tvsettings;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SeekBarPreference;

/** One physical millisecond readout, before the stock slider; never display raw ticks. */
public final class NativeSoundDelayPreference extends SeekBarPreference {
    private Integer milliseconds;
    public NativeSoundDelayPreference(Context context) {
        super(context);
        setShowSeekBarValue(false);
    }
    public void setMilliseconds(Integer value) {
        if(!java.util.Objects.equals(milliseconds,value)) {milliseconds=value;notifyChanged();}
    }
    @Override public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        int valueId=NativeCardTheme.resourceId(getContext(),"seekbar_value");
        int seekId=NativeCardTheme.resourceId(getContext(),"seekbar");
        View value=valueId==0?null:holder.findViewById(valueId);
        View seek=seekId==0?null:holder.findViewById(seekId);
        if(!(value instanceof TextView)) return;
        TextView label=(TextView)value;
        label.setText(milliseconds==null?"— мс":milliseconds+" мс");
        label.setVisibility(View.VISIBLE);label.setSingleLine(true);
        label.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        if(label.getParent() instanceof LinearLayout && seek!=null && seek.getParent()==label.getParent()) {
            LinearLayout strip=(LinearLayout)label.getParent();strip.setGravity(Gravity.CENTER_VERTICAL);
            if(strip.indexOfChild(label)>strip.indexOfChild(seek)) {strip.removeView(label);strip.addView(label,0);}
            LinearLayout.LayoutParams params=(LinearLayout.LayoutParams)label.getLayoutParams();
            params.width=ViewGroup.LayoutParams.WRAP_CONTENT;params.height=ViewGroup.LayoutParams.WRAP_CONTENT;
            params.weight=0;params.gravity=Gravity.CENTER_VERTICAL;params.setMarginEnd(NativeCardTheme.dp(getContext(),12));
            label.setLayoutParams(params);
            label.setMinWidth(NativeCardTheme.dp(getContext(),64));
        }
    }
}
