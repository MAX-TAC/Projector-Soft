package dev.projectorsoft.tvsettings;

import android.provider.Settings;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33, shadows=FunctionalRepairsUiTest.SerializedGlobal.class)
public class HdrPictureModesUiTest {
    static class Reader implements OemPictureModes.Reader {
        int min=16, max=22;
        String family="hdr10";
        String[] names={"Пользовательский (HDR10)","Стандартный (HDR10)","Яркий (HDR10)"};
        public int range(String key) {return key.equals("g_video__vid_pic_"+family+"_min_max") ? (max<<16)|min : -1;}
        public String[] labels(String key) {return names;}
        public String[][] base() {return new String[][]{{"Пользовательский","Стандартный"},{"0","7"}};}
    }
    @Test public void hdrFamilyUsesOriginalMinimumAndDoesNotGuessTranslatedUserName() throws Exception {
        Reader reader=new Reader();
        reader.names[0]="Custom translated label";
        OemPictureModes.Catalog catalog=OemPictureModes.resolve(16,reader);
        assertEquals(Integer.valueOf(16),catalog.user);
        assertArrayEquals(new String[]{"16","17","18"},catalog.table[1]);
        assertTrue(PictureUserEditPolicy.allows("8054",java.util.Map.of(PicturePanelState.MODE,16),catalog.table,catalog.user));
        assertFalse(PictureUserEditPolicy.allows("8054",java.util.Map.of(PicturePanelState.MODE,17),catalog.table,catalog.user));
    }
    @Test public void hlgAndHdr10PlusUseTheirOwnOffsets() throws Exception {
        for(String family:new String[]{"hlg","hdr10plus"}) {
            Reader reader=new Reader();reader.family=family;reader.min=32;reader.max=38;
            assertEquals(Integer.valueOf(32),OemPictureModes.resolve(32,reader).user);
        }
    }
    @Test public void malformedRangeAndMissingLabelsNeverInventHdrUser() throws Exception {
        Reader reader=new Reader();reader.max=15;
        OemPictureModes.Catalog catalog=OemPictureModes.resolve(16,reader);
        assertFalse(PictureUserEditPolicy.allows("8054",java.util.Map.of(PicturePanelState.MODE,16),catalog.table,catalog.user));
        reader.max=22;reader.names=null;
        assertNull(OemPictureModes.resolve(16,reader).table);
        reader.names=new String[]{"A","B","C"};reader.max=17;
        assertNull(OemPictureModes.resolve(16,reader).table);
        assertEquals(Integer.valueOf(0),OemPictureModes.resolve(0,reader).user);
    }
    @Test public void productionAdapterShowsActualNameAndEnablesHdrUserThenTracksFactoryAndExternalChanges() {
        org.robolectric.shadows.ShadowSystemProperties.override("ro.rjpj.machine.id","8054");
        PictureSettingsActivity activity=Robolectric.buildActivity(PictureSettingsActivity.class).setup().get();
        NativeSections.Picture page=(NativeSections.Picture)activity.getSupportFragmentManager().findFragmentById(android.R.id.content);
        android.content.ContentResolver resolver=activity.getContentResolver();
        Settings.Global.putString(resolver,PicturePanelState.MODE,"16");
        Settings.Global.putString(resolver,PicturePanelState.TEMPERATURE,"0");
        Settings.Global.putString(resolver,PicturePanelState.HDR,"1");
        Settings.Global.putString(resolver,"picture_contrast","50");
        PreferenceScreen screen=page.getPreferenceManager().createPreferenceScreen(activity);
        NativePicturePanel panel=new NativePicturePanel(page,screen,NativePicturePanel.Page.PICTURE,
                new OemPictureModes.Options(activity,new Reader()),()->"AndroidVideo");
        Preference contrast=screen.findPreference("projectorsoft_picture_read_picture_contrast");
        Preference mode=screen.findPreference("projectorsoft_picture_read_picture_mode");
        assertTrue(contrast.isEnabled());assertEquals("Пользовательский",mode.getSummary());
        Settings.Global.putString(resolver,PicturePanelState.MODE,"17");panel.refresh();
        assertFalse(contrast.isEnabled());assertEquals("Стандартный",mode.getSummary());
        Settings.Global.putString(resolver,PicturePanelState.MODE,"16");panel.refresh();
        assertTrue(contrast.isEnabled());
        assertEquals("50",Settings.Global.getString(resolver,"picture_contrast"));
        assertEquals("16",Settings.Global.getString(resolver,PicturePanelState.MODE));
    }
    @Test public void suffixCleanupOnlyChangesDisplayText() {
        assertEquals("User",OemPictureModes.displayName("User (HDR10)"));
        assertEquals("User",OemPictureModes.displayName("User (HDR10Plus)"));
        assertEquals("User",OemPictureModes.displayName("User (HDR10+)"));
        assertEquals("Dolby Vision",OemPictureModes.displayName("Dolby Vision"));
    }
}
