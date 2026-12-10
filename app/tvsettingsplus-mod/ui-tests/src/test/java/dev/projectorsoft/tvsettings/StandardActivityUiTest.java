package dev.projectorsoft.tvsettings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import com.android.tv.settings.MainSettings;
import com.android.tv.settings.device.sound.SoundActivity;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33,qualifiers="w960dp-h540dp-land-television-xhdpi")
public class StandardActivityUiTest {
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void panelReallyBlendsBlackAt75PercentWithoutFadingTheContainer() {
        Activity activity=Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout panel=new FrameLayout(activity);
        NativeCardTheme.Palette palette=NativeCardTheme.palette(activity);
        NativeCardTheme.panel(panel,palette);
        Bitmap image=Bitmap.createBitmap(100,100,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);canvas.drawColor(Color.WHITE);
        panel.getBackground().setBounds(0,0,100,100);panel.getBackground().draw(canvas);
        assertEquals(64,Color.red(image.getPixel(50,50)));
        assertEquals(64,Color.green(image.getPixel(50,50)));
        assertEquals(64,Color.blue(image.getPixel(50,50)));
        assertEquals(1f,panel.getAlpha(),0f);
        assertEquals(View.LAYER_TYPE_NONE,panel.getLayerType());
        assertEquals(0xbf000000,((ColorDrawable)panel.getBackground()).getColor());
        // Existing row/control colors continue to use their original installer palette.
        assertEquals(palette.surface,palette.primaryText.getColorForState(new int[]{android.R.attr.state_enabled,android.R.attr.state_focused},0));
        assertNotEquals(palette.surface,NativeCardTheme.PANEL_BACKGROUND_ARGB);
    }

    @Test public void actualLeanbackHasOnePanelFillAcrossRepeatedLayoutAndTwoFragmentRoots() {
        CardThemeUiTest.StockPaneActivity activity=Robolectric.buildActivity(CardThemeUiTest.StockPaneActivity.class).setup().visible().get();
        View decor=activity.getWindow().getDecorView();
        for(int i=0;i<4;i++){
            decor.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY));
            decor.layout(0,0,1920,1080);decor.getViewTreeObserver().dispatchOnGlobalLayout();
        }
        ViewGroup host=activity.findViewById(NativeCardTheme.resourceId(activity,"settings_preference_fragment_container"));
        assertEquals(0xbf000000,((ColorDrawable)host.getBackground()).getColor());
        FrameLayout arriving=new FrameLayout(activity),leaving=new FrameLayout(activity);
        host.addView(arriving);host.addView(leaving);
        int count=host.getChildCount();Object background=host.getBackground();
        for(int i=0;i<100;i++){
            NativeCardTheme.prepareLeanbackPaneHost(host,NativeCardTheme.palette(activity));
            NativeCardTheme.panel(arriving,NativeCardTheme.palette(activity));
            NativeCardTheme.panel(leaving,NativeCardTheme.palette(activity));
        }
        assertEquals(count,host.getChildCount());assertSame(background,host.getBackground());
        assertEquals(Color.TRANSPARENT,((ColorDrawable)arriving.getBackground()).getColor());
        assertEquals(Color.TRANSPARENT,((ColorDrawable)leaving.getBackground()).getColor());
        assertEquals(0f,arriving.getElevation(),0f);assertEquals(1f,host.getAlpha(),0f);
    }

    @Test public void alertWindowDoesNotDrawAnAdditionalTranslucentContentFill() {
        Activity activity=Robolectric.buildActivity(Activity.class).setup().get();
        AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("Режим").setMessage("Выбор").create();
        dialog.show();NativeCardTheme.styleDialog(dialog);
        GradientDrawable fill=(GradientDrawable)dialog.getWindow().getDecorView().getBackground();
        assertEquals(0xbf000000,fill.getColor().getDefaultColor());
        assertEquals(Color.TRANSPARENT,((ColorDrawable)dialog.findViewById(android.R.id.content).getBackground()).getColor());
        assertTrue(dialog.findViewById(android.R.id.content).getBackground() instanceof NativeCardTheme.RoundedSurface);
        NativeCardTheme.RoundedSurface outline=(NativeCardTheme.RoundedSurface)dialog.findViewById(android.R.id.content).getBackground();
        assertEquals(fill.getCornerRadius(),outline.radius,0f);
        dialog.dismiss();
    }

    @Test public void standardBluetoothActionOpensActualListWithinOriginalMainSettings() {
        MainSettings activity=Robolectric.buildActivity(MainSettings.class,new Intent("android.settings.BLUETOOTH_SETTINGS")).setup().get();
        assertTrue(activity.getSupportFragmentManager().findFragmentById(android.R.id.content) instanceof NativeBluetoothPage);
        assertNull(shadowOf(activity).getNextStartedActivity());
    }

    @Test public void originalSoundDefaultRunsItsCallbackBeforeProviderRootReplacement() {
        SoundActivity activity=Robolectric.buildActivity(SoundActivity.class,new Intent("android.settings.SOUND_SETTINGS")).setup().get();
        assertTrue(activity.originalCallback);
        assertTrue(activity.getSupportFragmentManager().findFragmentById(android.R.id.content) instanceof NativeSections.Sound);
        assertNull(shadowOf(activity).getNextStartedActivity());
    }

    @Test public void compatibilityAliasSelectsEqualizerWithoutAnotherActivityOrExternalFragmentInjection() {
        Intent intent=new Intent().setClassName("com.android.tv.settings","dev.projectorsoft.tvsettings.EqualizerSettingsActivity")
                .putExtra("fragment","com.android.tv.settings.FactoryResetFragment");
        SoundActivity activity=Robolectric.buildActivity(SoundActivity.class,intent).setup().get();
        assertFalse(activity.originalCallback);
        assertTrue(activity.getSupportFragmentManager().findFragmentById(android.R.id.content) instanceof NativeSections.Equalizer);
        assertNull(shadowOf(activity).getNextStartedActivity());
    }

    @Test public void specialOemFragmentsAndPowerExtrasKeepTheirOriginalMeaning() {
        String[] preserved={"com.android.tv.settings.partnercustomizer.picture.PictureModeFragment",
            "com.android.tv.settings.partnercustomizer.picture.DisplayModeFragment",
            "com.android.tv.settings.device.sound.SoundModeFragment",
            "com.android.tv.settings.device.sound.SoundSpeakerStatusFragment",
            "com.android.tv.settings.accounts.BasicModeAccountsAndSignInInfoFragment"};
        Bundle hotkey=new Bundle();hotkey.putBoolean("mIsHotKey",true);
        for(String name:preserved)assertEquals(name,StockActivityRoutes.fragmentName(name,hotkey));
        String power="com.android.tv.settings.partnercustomizer.power.PowerFragment";
        assertEquals(power,StockActivityRoutes.fragmentName(power,hotkey));
        assertEquals(NativePage.POWER.fragment,StockActivityRoutes.fragmentName(power,null));
        assertTrue(hotkey.getBoolean("mIsHotKey"));
    }

    @Test public void standardSoundRemoteKeysTargetOriginalActivitiesAndBackRemainsNative() {
        SoundActivity activity=Robolectric.buildActivity(SoundActivity.class).setup().get();
        assertTrue(activity.onKeyUp(KeyEvent.KEYCODE_TV_INPUT,new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_TV_INPUT)));
        assertEquals(NativePage.SOURCES.activityName,shadowOf(activity).getNextStartedActivity().getComponent().getClassName());
        assertFalse(StockActivityRoutes.onKeyUp(activity,KeyEvent.KEYCODE_BACK,new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_BACK)));
        assertTrue(activity.onKeyUp(KeyEvent.KEYCODE_SETTINGS,new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_SETTINGS)));
        assertEquals(StockMainSettingsMenu.STOCK_MAIN,shadowOf(activity).getNextStartedActivity().getComponent().getClassName());
    }

    @Test public void originalMainRootDoesNotConsumeKeysOwnedByTheSystemRemoteHandler() {
        MainSettings activity=Robolectric.buildActivity(MainSettings.class).setup().get();
        for(int key:new int[]{KeyEvent.KEYCODE_SETTINGS,KeyEvent.KEYCODE_TV_INPUT,KeyEvent.KEYCODE_BACK})
            assertFalse(StockActivityRoutes.onKeyUp(activity,key,new KeyEvent(KeyEvent.ACTION_UP,key)));
        assertNull(shadowOf(activity).getNextStartedActivity());
    }
}
