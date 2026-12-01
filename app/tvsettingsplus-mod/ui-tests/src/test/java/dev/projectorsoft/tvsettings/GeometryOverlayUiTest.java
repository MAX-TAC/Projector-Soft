package dev.projectorsoft.tvsettings;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import dev.projectorsoft.geometry.GeometryOverlay;
import dev.projectorsoft.geometry.GeometryState;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowSystemProperties;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33)
public class GeometryOverlayUiTest {
    public static class FourCornerActivity extends Activity {}
    @Test public void openingRefreshingAndDrawingNeverWritesGeometryOrTakesFocus() {
        Activity activity=Robolectric.buildActivity(FourCornerActivity.class).setup().get();
        FrameLayout root=new FrameLayout(activity);activity.setContentView(root);
        for(String suffix:GeometryState.SUFFIX)
            ShadowSystemProperties.override("persist.rjpj.fourcorner.keystone_"+suffix,"0");
        GeometryOverlay.refresh(activity);GeometryOverlay.refresh(activity);
        assertEquals(1,root.getChildCount());
        View view=root.getChildAt(0);
        assertFalse(view.isFocusable());assertFalse(view.isClickable());
        root.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY));
        root.layout(0,0,1920,1080);
        root.draw(new Canvas(Bitmap.createBitmap(1920,1080,Bitmap.Config.ARGB_8888)));
        assertEquals(1,root.getChildCount());
        // A subsequent snapshot reflects external OEM changes, not a local replay.
        ShadowSystemProperties.override("persist.rjpj.fourcorner.keystone_ltx","12");
        GeometryOverlay.refresh(activity);
        assertEquals(1,root.getChildCount());
        try {
            assertEquals("12",Class.forName("android.os.SystemProperties").getMethod("get",String.class)
                    .invoke(null,"persist.rjpj.fourcorner.keystone_ltx"));
        }catch(Exception e){throw new AssertionError(e);}
    }
    @Test public void malformedOrMissingStateDoesNotDisableOriginalControls() {
        Activity activity=Robolectric.buildActivity(FourCornerActivity.class).setup().get();
        FrameLayout root=new FrameLayout(activity);View control=new View(activity);control.setFocusable(true);
        root.addView(control);activity.setContentView(root);
        ShadowSystemProperties.override("persist.rjpj.fourcorner.keystone_ltx","bad");
        GeometryOverlay.refresh(activity);
        assertTrue(control.isFocusable());assertEquals(View.VISIBLE,control.getVisibility());
        assertEquals(2,root.getChildCount());
    }
}
