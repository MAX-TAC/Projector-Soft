package dev.projectorsoft.tvsettings;

import android.transition.Slide;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import androidx.fragment.app.Fragment;

/** Translate the whole picture page; never animate independent row bounds on profile refresh. */
final class NativePictureTransitions {
    static void prepare(Fragment fragment,View root) {
        boolean picker=NativeOemScreens.PICTURE.equals(fragment.getClass().getName());
        if(!picker && !(fragment instanceof NativeSections.Picture)) return;
        if(root instanceof ViewGroup)((ViewGroup)root).setTransitionGroup(true);
        fragment.setEnterTransition(slide(Gravity.END,root));
        fragment.setReturnTransition(slide(Gravity.END,root));
        fragment.setExitTransition(slide(Gravity.START,root));
        fragment.setReenterTransition(slide(Gravity.START,root));
        fragment.setSharedElementEnterTransition(null);fragment.setSharedElementReturnTransition(null);
    }
    private static Slide slide(int edge,View root) {
        Slide slide=new Slide(edge);slide.setDuration(NativeOverlayWindow.OPEN_DURATION_MS);
        if(root!=null)slide.addTarget(root);
        return slide;
    }
}
