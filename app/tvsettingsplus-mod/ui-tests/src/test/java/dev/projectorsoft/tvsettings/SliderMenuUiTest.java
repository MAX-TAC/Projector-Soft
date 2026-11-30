package dev.projectorsoft.tvsettings;

import android.app.Activity;
import android.app.Dialog;
import android.os.Looper;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import org.junit.Test;
import org.junit.After;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33, qualifiers="w960dp-h540dp-land-television-xhdpi")
public class SliderMenuUiTest {
    private final List<NativeOverlayWindow.MenuSuspension> covers = new ArrayList<>();
    private final List<Activity> owners = new ArrayList<>();

    private NativeOverlayWindow.MenuSuspension hide(Activity owner, Dialog dialog,
            android.content.DialogInterface.OnDismissListener listener) {
        NativeOverlayWindow.MenuSuspension cover = NativeOverlayWindow.hideMenusForDialog(owner, dialog, listener);
        covers.add(cover);
        return cover;
    }

    @After public void releaseCoversEvenWhenAnAssertionFails() {
        for (NativeOverlayWindow.MenuSuspension cover : covers) cover.close();
        for (Activity owner : owners) owner.finish();
    }

    private CardThemeUiTest.StockPaneActivity menu() {
        CardThemeUiTest.StockPaneActivity activity = Robolectric.buildActivity(
                CardThemeUiTest.StockPaneActivity.class).setup().visible().get();
        settle(activity);
        owners.add(activity);
        return activity;
    }

    private void settle(Activity activity) {
        for (int i=0; i<3; i++) {
            View decor = activity.getWindow().getDecorView();
            decor.measure(View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY));
            decor.layout(0, 0, 1920, 1080);
            decor.getViewTreeObserver().dispatchOnGlobalLayout();
            shadowOf(Looper.getMainLooper()).idleFor(300, TimeUnit.MILLISECONDS);
        }
    }

    private View content(Activity activity) { return activity.findViewById(android.R.id.content); }

    private Dialog popup(Activity owner) {
        Dialog dialog = new Dialog(owner);
        dialog.setContentView(new TextView(owner));
        return dialog;
    }

    @Test public void sliderHidesBothSettingsInstancesAndRestoresTheSamePageAndFocus() {
        Activity underlying = menu();
        CardThemeUiTest.StockPaneActivity foreground = menu();
        CardThemeUiTest.StockPane navigator = (CardThemeUiTest.StockPane) foreground
                .getSupportFragmentManager().findFragmentById(android.R.id.content);
        NativeSections.System page = new NativeSections.System();
        navigator.startPreferenceFragment(page);
        navigator.getChildFragmentManager().executePendingTransactions();
        settle(foreground);
        int backStack = navigator.getChildFragmentManager().getBackStackEntryCount();
        View focus = page.getListView().getChildAt(0);
        assertTrue(focus.requestFocus());
        assertSame(focus, ((ViewGroup) content(foreground)).findFocus());
        content(underlying).setAlpha(.7f);
        String original = Settings.Global.getString(foreground.getContentResolver(), "picture_contrast");
        AtomicInteger dismissed = new AtomicInteger();
        Dialog dialog = popup(foreground);
        NativeOverlayWindow.MenuSuspension hidden = hide(
                foreground, dialog, item -> dismissed.incrementAndGet());
        dialog.show();
        assertEquals(0f, content(underlying).getAlpha(), 0f);
        assertEquals(0f, content(foreground).getAlpha(), 0f);
        assertEquals(View.VISIBLE, content(foreground).getVisibility());
        assertTrue(dialog.isShowing());
        dialog.dismiss();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(.7f, content(underlying).getAlpha(), 0f);
        assertEquals(1f, content(foreground).getAlpha(), 0f);
        assertEquals(1, dismissed.get());
        assertTrue(navigator.getChildFragmentManager().getFragments().contains(page));
        assertEquals(backStack, navigator.getChildFragmentManager().getBackStackEntryCount());
        assertSame(focus, ((ViewGroup) content(foreground)).findFocus());
        assertEquals(original, Settings.Global.getString(foreground.getContentResolver(), "picture_contrast"));
        hidden.close(); // idempotent cleanup on a partial-open/error path
        assertEquals(.7f, content(underlying).getAlpha(), 0f);
        foreground.finish(); underlying.finish();
    }

    @Test public void backCancelsThePopupAndShowsTheOriginalMenuAgain() {
        Activity owner = menu();
        Dialog dialog = popup(owner);
        hide(owner, dialog, null);
        dialog.show();
        // Exercise Dialog's Back/cancel path directly. Synthetic API33 key dispatch can use
        // predictive-back settings from the test manifest, unlike the exact APK's targetSdk30.
        dialog.onBackPressed();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(dialog.isShowing());
        assertEquals(1f, content(owner).getAlpha(), 0f);
        owner.finish();
    }

    @Test public void nestedPopupsAndRepeatedOpeningDoNotRestoreMenusTooSoon() {
        Activity owner = menu();
        for (int repeat=0; repeat<2; repeat++) {
            Dialog first = popup(owner), second = popup(owner);
            NativeOverlayWindow.MenuSuspension a = hide(owner, first, null);
            NativeOverlayWindow.MenuSuspension b = hide(owner, second, null);
            first.show(); second.show();
            first.dismiss();
            shadowOf(Looper.getMainLooper()).idle();
            a.close();
            assertEquals(0f, content(owner).getAlpha(), 0f);
            second.cancel();
            shadowOf(Looper.getMainLooper()).idle();
            b.close();
            assertEquals(1f, content(owner).getAlpha(), 0f);
        }
        owner.finish();
    }

    @Test public void newlyAttachedMenuIsHiddenButAnUnrelatedActivityIsNot() {
        Activity owner = menu();
        Dialog dialog = popup(owner);
        hide(owner, dialog, null);
        dialog.show();
        Activity next = menu();
        Activity other = Robolectric.buildActivity(Activity.class).setup().visible().get();
        NativeOverlayWindow.apply(other); // no recognized settings surface
        assertEquals(0f, content(next).getAlpha(), 0f);
        assertEquals(1f, content(other).getAlpha(), 0f);
        dialog.dismiss();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1f, content(next).getAlpha(), 0f);
        next.finish(); other.finish(); owner.finish();
    }

    @Test public void failedOpenCanReleaseTheCoverWithoutShowingADialog() {
        Activity owner = menu();
        content(owner).setVisibility(View.INVISIBLE);
        content(owner).setAlpha(.6f);
        NativeOverlayWindow.MenuSuspension hidden = hide(owner, popup(owner), null);
        assertEquals(0f, content(owner).getAlpha(), 0f);
        hidden.close(); hidden.close();
        assertEquals(.6f, content(owner).getAlpha(), 0f);
        assertEquals(View.INVISIBLE, content(owner).getVisibility());
        owner.finish();
    }

    @Test public void aFailingDismissCallbackStillRestoresMenus() {
        Activity owner = menu();
        Dialog dialog = popup(owner);
        NativeOverlayWindow.MenuSuspension hidden = hide(owner, dialog,
                item -> { throw new IllegalStateException("simulated callback failure"); });
        dialog.show();
        dialog.dismiss();
        try {
            shadowOf(Looper.getMainLooper()).idle();
            fail("callback failure must be observable");
        } catch (IllegalStateException expected) {
            assertEquals("simulated callback failure", expected.getMessage());
        } finally {
            hidden.close();
        }
        assertEquals(1f, content(owner).getAlpha(), 0f);
        owner.finish();
    }
}
