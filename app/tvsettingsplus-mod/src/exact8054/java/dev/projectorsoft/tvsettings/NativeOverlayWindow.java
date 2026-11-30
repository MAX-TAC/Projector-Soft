package dev.projectorsoft.tvsettings;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;
import java.lang.ref.WeakReference;

/** Common presentation hook in the original stock Activity, including its nested fragments. */
public final class NativeOverlayWindow {
    static final int TWO_PANEL_ROOT = 0x7f0a04d9;
    static final int OPEN_DURATION_MS = 190;
    private static final int SESSION_TAG = 0x7e0d0810;
    private static final String TAG = "TvSettingsPlusMOD";

    private NativeOverlayWindow() {}

    public static void apply(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        try {
            ViewGroup content = activity.findViewById(android.R.id.content);
            if (content == null) return;
            if (activity instanceof ModSettingsActivity
                    || StockMainSettingsMenu.STOCK_MAIN.equals(activity.getClass().getName())) transparent(activity, content);
            if (content.getTag(SESSION_TAG) == null) {
                Session session = new Session(activity, content);
                content.setTag(SESSION_TAG, session);
                content.addOnAttachStateChangeListener(session);
                session.observe();
                content.post(session::onGlobalLayout);
            }
        } catch (RuntimeException | LinkageError error) {
            Log.w(TAG, "Settings card presentation unavailable", error);
        }
    }

    private static void transparent(Activity activity, ViewGroup content) {
        Window window = activity.getWindow();
        if (window == null) return;
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(0f);
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setFormat(PixelFormat.TRANSLUCENT);
        content.setBackgroundColor(Color.TRANSPARENT);
        activity.overridePendingTransition(0, 0);
    }

    private static final class Session extends FragmentManager.FragmentLifecycleCallbacks
            implements ViewTreeObserver.OnGlobalLayoutListener, View.OnAttachStateChangeListener {
        final WeakReference<Activity> owner;
        final ViewGroup content;
        final NativeCardTheme.Palette palette;
        FragmentManager fragments;
        boolean observing, styling, opened, windowReady;

        Session(Activity owner, ViewGroup content) {
            this.owner = new WeakReference<>(owner);
            this.content = content;
            palette = NativeCardTheme.palette(owner);
        }

        void observe() {
            if (observing) return;
            content.getViewTreeObserver().addOnGlobalLayoutListener(this);
            Activity activity = owner.get();
            if (activity instanceof FragmentActivity) {
                fragments = ((FragmentActivity) activity).getSupportFragmentManager();
                fragments.registerFragmentLifecycleCallbacks(this, true);
            }
            observing = true;
        }

        @Override public void onGlobalLayout() {
            Activity activity = owner.get();
            if (styling || activity == null || activity.isFinishing() || activity.isDestroyed()) return;
            View root = content.findViewById(TWO_PANEL_ROOT);
            if (root == null) {
                int main = NativeCardTheme.resourceId(activity, "main_frame");
                root = main == 0 ? null : content.findViewById(main);
            }
            // Custom full-screen calibration/editors have their own geometry, not this menu surface.
            if (root == null) return;
            styling = true;
            try {
                if (!windowReady) {
                    transparent(activity, content);
                    windowReady = true;
                }
                if (root.getId() == TWO_PANEL_ROOT) {
                    NativeCardTheme.transparentSurface(root);
                    clearTwoPanelSpacers(root);
                }
                NativeCardTheme.scan(root, palette);
                if (!opened && root.getWidth() > 0) {
                    opened = true;
                    open(root);
                }
            } catch (RuntimeException | LinkageError error) {
                Log.w(TAG, "Cannot style a settings view", error);
            } finally {
                styling = false;
            }
        }

        private void clearTwoPanelSpacers(View root) {
            int id = NativeCardTheme.resourceId(root.getContext(), "linearlayout");
            View linear = id == 0 ? null : root.findViewById(id);
            if (!(linear instanceof ViewGroup)) return;
            ViewGroup strip = (ViewGroup) linear;
            NativeCardTheme.transparentSurface(strip);
            for (int i = 0; i < strip.getChildCount(); i++) {
                View child = strip.getChildAt(i);
                if (NativeCardTheme.isPaneHost(child)) NativeCardTheme.preparePaneHost((ViewGroup) child);
                else if (child instanceof FrameLayout && child.getId() == View.NO_ID)
                    NativeCardTheme.transparentSurface(child);
            }
        }

        private void open(View root) {
            if (!ValueAnimator.areAnimatorsEnabled()) return;
            float distance = Math.min(root.getWidth(), NativeCardTheme.dp(root.getContext(), 380));
            root.setTranslationX(distance);
            root.setAlpha(0f);
            root.animate().translationX(0f).alpha(1f).setDuration(OPEN_DURATION_MS)
                    .setInterpolator(new DecelerateInterpolator(1.5f)).start();
        }

        @Override public void onFragmentViewCreated(FragmentManager manager, Fragment fragment, View view, Bundle saved) {
            content.post(this::onGlobalLayout);
        }

        @Override public void onFragmentStarted(FragmentManager manager, Fragment fragment) {
            if (windowReady && fragment instanceof DialogFragment) {
                try { NativeCardTheme.styleDialog(((DialogFragment) fragment).getDialog()); }
                catch (RuntimeException error) { Log.w(TAG, "Dialog card presentation unavailable", error); }
            }
        }

        @Override public void onViewAttachedToWindow(View view) { observe(); }

        @Override public void onViewDetachedFromWindow(View view) {
            if (content.getViewTreeObserver().isAlive())
                content.getViewTreeObserver().removeOnGlobalLayoutListener(this);
            if (fragments != null) fragments.unregisterFragmentLifecycleCallbacks(this);
            fragments = null;
            observing = false;
        }
    }
}
