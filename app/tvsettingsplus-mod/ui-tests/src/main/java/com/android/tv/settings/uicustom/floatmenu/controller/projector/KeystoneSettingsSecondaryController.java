package com.android.tv.settings.uicustom.floatmenu.controller.projector;
/** Test-only exact callback shape. Excluded from the production module DEX. */
public class KeystoneSettingsSecondaryController {
 public static int calls; public static boolean refuse;
 public KeystoneSettingsSecondaryController() {}
 private void setPowerOnAutoKeystone(boolean enabled) throws Exception {
  calls++; if(refuse) throw new IllegalStateException("OEM refusal");
  Class.forName("android.os.SystemProperties").getMethod("set",String.class,String.class)
   .invoke(null,"persist.rjpj.autokeystone.poweron",enabled?"1":"0");
 }
}
