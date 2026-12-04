package dev.projectorsoft.tvsettings;

import android.transition.Slide;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceFragmentCompat;
import androidx.leanback.preference.LeanbackPreferenceDialogFragmentCompat;

/** One horizontal transition for preference pages/pickers, never independent row bounds. */
final class NativePictureTransitions {
    static void prepare(Fragment fragment,View root) {
        if(!(fragment instanceof PreferenceFragmentCompat)
                && !(fragment instanceof LeanbackPreferenceDialogFragmentCompat)) return;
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
