package dev.projectorsoft.tvsettings;
import android.os.Looper;
import android.transition.*;
import android.view.*;
import androidx.fragment.app.*;
import com.android.tv.settings.partnercustomizer.picture.PictureModeFragment;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
@RunWith(RobolectricTestRunner.class) @Config(sdk=33)
public class PictureTransitions246UiTest {
 @Test public void pictureAndPickerTranslateWholeRootWithoutChangingRowBounds(){
  for(Fragment page:new Fragment[]{new NativeSections.Picture(),new PictureModeFragment()}){
   android.widget.FrameLayout root=new android.widget.FrameLayout(RuntimeEnvironment.getApplication());NativePictureTransitions.prepare(page,root);
   assertTrue(root.isTransitionGroup());
   for(Object animation:new Object[]{page.getEnterTransition(),page.getExitTransition(),page.getReenterTransition(),page.getReturnTransition()}){
    assertTrue(animation instanceof Slide);Slide slide=(Slide)animation;assertEquals(190,slide.getDuration());assertEquals(1,slide.getTargets().size());assertSame(root,slide.getTargets().get(0));
   }
   assertEquals(Gravity.END,((Slide)page.getReturnTransition()).getSlideEdge());assertEquals(Gravity.START,((Slide)page.getReenterTransition()).getSlideEdge());assertNull(page.getSharedElementReturnTransition());assertEquals(1f,root.getScaleX(),0f);assertEquals(1f,root.getScaleY(),0f);
  }
 }
 @Test public void otherPageAnimationsAreNotReplaced(){Fragment page=new NativeSections.System();Fade old=new Fade();page.setReturnTransition(old);NativePictureTransitions.prepare(page,new View(RuntimeEnvironment.getApplication()));assertSame(old,page.getReturnTransition());}
 @Test public void selectingProfileKeepsStockCallbackAndPopsBackToSamePicturePage(){
  OemScreens243UiTest.Host host=Robolectric.buildActivity(OemScreens243UiTest.Host.class).setup().get();FragmentManager fm=host.getSupportFragmentManager();NativeSections.Picture picture=new NativeSections.Picture();fm.beginTransaction().add(android.R.id.content,picture).commitNow();
  PictureModeFragment picker=new PictureModeFragment();picker.popOnSelect=true;fm.beginTransaction().replace(android.R.id.content,picker).addToBackStack("profile").commit();fm.executePendingTransactions();
  assertTrue(picker.getReturnTransition() instanceof Slide);assertEquals(1,fm.getBackStackEntryCount());androidx.preference.Preference row=picker.findPreference("16");row.getOnPreferenceClickListener().onPreferenceClick(row);fm.executePendingTransactions();shadowOf(Looper.getMainLooper()).idle();assertEquals(1,picker.callbacks);assertEquals(0,fm.getBackStackEntryCount());assertSame(picture,fm.findFragmentById(android.R.id.content));assertTrue(picture.getReenterTransition() instanceof Slide);
 }
}
