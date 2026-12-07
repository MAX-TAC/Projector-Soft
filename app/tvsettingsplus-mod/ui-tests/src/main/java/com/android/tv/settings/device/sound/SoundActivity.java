package com.android.tv.settings.device.sound;
import androidx.fragment.app.Fragment;
import com.android.tv.settings.TvSettingsActivity;
import com.android.tv.settings.overlay.FlavorUtils;
/** Fixture mirrors exact default/hotkey branching; real CommonActivity is assembled from STOCK. */
public class SoundActivity extends TvSettingsActivity {
 public boolean originalCallback;
 @Override protected Fragment createSettingsFragment(){
  Fragment selected=dev.projectorsoft.tvsettings.StockActivityRoutes.create(this);if(selected!=null)return selected;
  originalCallback=true;
  return FlavorUtils.getFeatureFactory(this).getSettingsFragmentProvider().newSettingsFragment(
    "com.android.tv.settings.device.sound.SoundFragment",null);
 }
}
