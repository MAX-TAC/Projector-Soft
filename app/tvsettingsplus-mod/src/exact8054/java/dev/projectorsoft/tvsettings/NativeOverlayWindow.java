package dev.projectorsoft.tvsettings;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.DialogInterface;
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
import androidx.leanback.preference.LeanbackPreferenceDialogFragmentCompat;
import androidx.preference.DialogPreference;
import androidx.preference.PreferenceDialogFragmentCompat;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Common presentation hook in the original stock Activity, including its nested fragments. */
public final class NativeOverlayWindow {
    static final int TWO_PANEL_ROOT = 0x7f0a04d9;
    static final int OPEN_DURATION_MS = 190;
    private static final int SESSION_TAG = 0x7e0d0810;
    private static final String TAG = "TvSettingsPlusMOD";
    private static final List<WeakReference<Session>> SESSIONS = new ArrayList<>();
    private static int hiddenMenuDialogs;
    private static Application application;
    private static WeakReference<Activity> foreground = new WeakReference<>(null);

    private static void watchActivities(Activity owner) {
        Application app = owner.getApplication();
        if (application == app) return;
        application = app;
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityResumed(Activity activity) {
                foreground = new WeakReference<>(activity);
                for (Session session : sessions()) {
                    if (session.owner.get() == activity && hiddenMenuDialogs == 0) session.restoreMenu();
                    else session.hideMenu();
                }
            }
            @Override public void onActivityPaused(Activity activity) {
                for (Session session : sessions()) if (session.owner.get() == activity) session.hideMenu();
                if (foreground.get() == activity) foreground.clear();
            }
            @Override public void onActivityCreated(Activity a, Bundle b) {
                // Legacy entry points do not all extend TvSettingsActivity. Observe their
                // original hierarchy too; custom full-screen editors without a menu frame
                // are left intact by Session.onGlobalLayout.
                if (a.getClass().getName().startsWith("com.android.tv.settings.")) apply(a);
            }
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityStopped(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            @Override public void onActivityDestroyed(Activity a) {}
        });
    }

    /** Keep the OEM scene's enter action (including startup verification and fragment commit),
     * but let the stable card host own its one entrance animation. */
    public static void enterScene(android.transition.Scene scene, android.transition.Transition original) {
        android.transition.TransitionManager.go(scene, null);
    }

    private NativeOverlayWindow() {}

    private static List<Session> sessions() {
        List<Session> result = new ArrayList<>();
        Iterator<WeakReference<Session>> iterator = SESSIONS.iterator();
        while (iterator.hasNext()) {
            Session session = iterator.next().get();
            Activity activity = session == null ? null : session.owner.get();
            if (activity == null || activity.isDestroyed()) iterator.remove();
            else result.add(session);
        }
        return result;
    }

    /** A translucent settings Activity can have another settings/launcher instance underneath it.
     * Hide their menu contents together, without touching the task, fragments or visibility/focus. */
    static MenuSuspension hideMenusForDialog(Activity owner, Dialog dialog,
            DialogInterface.OnDismissListener dismissed) {
        apply(owner);
        MenuSuspension suspension = new MenuSuspension();
        try {
            dialog.setOnDismissListener(item -> {
                try { if (dismissed != null) dismissed.onDismiss(item); }
                finally { suspension.close(); }
            });
            return suspension;
        } catch (RuntimeException | LinkageError failure) {
            suspension.close();
            throw failure;
        }
    }

    static final class MenuSuspension implements AutoCloseable {
        private boolean closed;
        private MenuSuspension() {
            hiddenMenuDialogs++;
            for (Session session : sessions()) session.hideMenu();
        }
        @Override public void close() {
            if (closed) return;
            closed = true;
            if (--hiddenMenuDialogs == 0)
                for (Session session : sessions())
                    if (session.owner.get() == foreground.get()) session.restoreMenu();
        }
    }

    public static void apply(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        try {
            watchActivities(activity);
            if (foreground.get() == null) foreground = new WeakReference<>(activity);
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

    /** Programmatically created preferences set their row title after construction.
     * DialogPreference only copies that title during construction, so its dialog title
     * can remain empty. Both stock one- and two-pane pickers use this same contract. */
    private static DialogPreference dialogPreference(Fragment fragment) {
        if (fragment instanceof LeanbackPreferenceDialogFragmentCompat)
            return ((LeanbackPreferenceDialogFragmentCompat) fragment).getPreference();
        if (fragment instanceof PreferenceDialogFragmentCompat)
            return ((PreferenceDialogFragmentCompat) fragment).getPreference();
        return null;
    }

    /** Apply the stock capability policy before the first adapter/view is drawn.
     * onResume continues to refresh it normally. No PIN/user/admin policy is changed. */
    static void prepareStockSecurity(Fragment fragment) {
        if (!"com.android.tv.settings.system.SecurityFragment".equals(fragment.getClass().getName())) return;
        try {
            java.lang.reflect.Method refresh = fragment.getClass().getDeclaredMethod("refresh");
            refresh.setAccessible(true);
            refresh.invoke(fragment);
        } catch (ReflectiveOperationException | RuntimeException unavailable) {
            Log.w(TAG, "Initial stock security refresh unavailable", unavailable);
        }
    }

    static void prepareDialogTitle(Fragment fragment) {
        try {
            DialogPreference preference = dialogPreference(fragment);
            if (preference != null && android.text.TextUtils.isEmpty(preference.getDialogTitle()))
                preference.setDialogTitle(preference.getTitle());
        } catch (RuntimeException | LinkageError error) {
            Log.w(TAG, "Cannot prepare preference dialog heading", error);
        }
    }

    static void restoreDialogHeading(Fragment fragment, View view) {
        if (!(fragment instanceof LeanbackPreferenceDialogFragmentCompat) || view == null) return;
        try {
            DialogPreference preference = dialogPreference(fragment);
            int id = NativeCardTheme.resourceId(view.getContext(), "decor_title");
            View heading = id == 0 ? null : view.findViewById(id);
            if (preference != null && heading instanceof android.widget.TextView) {
                android.widget.TextView label = (android.widget.TextView) heading;
                // Saved state from an older build can still contain an empty title.
                if (android.text.TextUtils.isEmpty(label.getText())) {
                    CharSequence title = preference.getDialogTitle();
                    if (android.text.TextUtils.isEmpty(title)) title = preference.getTitle();
                    label.setText(title);
                    if (!android.text.TextUtils.isEmpty(title)) label.setVisibility(View.VISIBLE);
                }
            }
        } catch (RuntimeException | LinkageError error) {
            Log.w(TAG, "Cannot restore preference dialog heading", error);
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
        boolean menuHidden;
        float originalAlpha;

        Session(Activity owner, ViewGroup content) {
            this.owner = new WeakReference<>(owner);
            this.content = content;
            palette = NativeCardTheme.palette(owner);
        }

        void observe() {
            if (observing) return;
            if (!sessions().contains(this)) SESSIONS.add(new WeakReference<>(this));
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
                if (hiddenMenuDialogs > 0) hideMenu();
                if (root.getId() == TWO_PANEL_ROOT) {
                    NativeCardTheme.transparentSurface(root);
                    clearTwoPanelSpacers(root);
                }
                // A picker can coexist with the previous page during navigation.
                // Style each recognized menu frame, not only findViewById's first match.
                NativeOemScreens.updateAll(fragments);
                NativeCardTheme.scan(content, palette);
                if (!opened && root.getWidth() > 0) {
                    opened = true;
                    int hostId = NativeCardTheme.resourceId(activity, "settings_preference_fragment_container");
                    View host = hostId == 0 ? null : content.findViewById(hostId);
                    open(host == null ? root : host);
                }
            } catch (RuntimeException | LinkageError error) {
                Log.w(TAG, "Cannot style a settings view", error);
            } finally {
                styling = false;
            }
        }

        void hideMenu() {
            if (!windowReady || menuHidden) return;
            originalAlpha = content.getAlpha();
            menuHidden = true;
            content.setAlpha(0f);
        }

        void restoreMenu() {
            if (!menuHidden) return;
            content.setAlpha(originalAlpha);
            menuHidden = false;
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

        @Override public void onFragmentPreCreated(FragmentManager manager, Fragment fragment, Bundle saved) {
            NativeOemScreens.prepare(fragment);
            prepareDialogTitle(fragment);
        }

        @Override public void onFragmentCreated(FragmentManager manager, Fragment fragment, Bundle saved) {
            NativePictureTransitions.prepare(fragment,null);
            prepareStockSecurity(fragment);
            NativeOemScreens.update(fragment);
        }

        @Override public void onFragmentResumed(FragmentManager manager, Fragment fragment) {
            NativeOemScreens.update(fragment);
            // Leanback places GuidedStep editors in a sibling container while retaining
            // the preference pane underneath. Hide that pane, never the active editor.
            int id = NativeCardTheme.resourceId(content.getContext(), "settings_preference_fragment_container");
            View pane = id == 0 ? null : content.findViewById(id);
            if (pane != null && fragment.getView() != null) {
                if (fragment instanceof androidx.preference.PreferenceFragmentCompat
                        || fragment instanceof LeanbackPreferenceDialogFragmentCompat) pane.setVisibility(View.VISIBLE);
                else if (fragment instanceof androidx.leanback.app.GuidedStepSupportFragment
                        && !descendant(fragment.getView(), pane)) pane.setVisibility(View.INVISIBLE);
            }
        }

        private boolean descendant(View view, View ancestor) {
            while (view != null) {
                if (view == ancestor) return true;
                view = view.getParent() instanceof View ? (View) view.getParent() : null;
            }
            return false;
        }

        @Override public void onFragmentViewDestroyed(FragmentManager manager, Fragment fragment) {
            if (!(fragment instanceof androidx.leanback.app.GuidedStepSupportFragment)) return;
            // Some OEM editors add a sibling without pausing the preference fragment.
            // On pop there is then no preference onResume to restore the pane.
            if (!hasGuidedEditor(fragments, fragment)) {
                int id = NativeCardTheme.resourceId(content.getContext(), "settings_preference_fragment_container");
                View pane = id == 0 ? null : content.findViewById(id);
                if (pane != null) pane.setVisibility(View.VISIBLE);
            }
        }

        private boolean hasGuidedEditor(FragmentManager manager, Fragment excluded) {
            if (manager == null || manager.isDestroyed()) return false;
            for (Fragment fragment : manager.getFragments()) {
                if (fragment == excluded || !fragment.isAdded() || fragment.isHidden()) continue;
                if (fragment instanceof androidx.leanback.app.GuidedStepSupportFragment
                        && fragment.getView() != null) return true;
                if (hasGuidedEditor(fragment.getChildFragmentManager(), excluded)) return true;
            }
            return false;
        }

        @Override public void onFragmentViewCreated(FragmentManager manager, Fragment fragment, View view, Bundle saved) {
            NativePictureTransitions.prepare(fragment,view);
            restoreDialogHeading(fragment, view);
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
            restoreMenu();
            if (content.getViewTreeObserver().isAlive())
                content.getViewTreeObserver().removeOnGlobalLayoutListener(this);
            if (fragments != null) fragments.unregisterFragmentLifecycleCallbacks(this);
            fragments = null;
            observing = false;
        }
    }
}
