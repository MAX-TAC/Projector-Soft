package com.mediatek.support.androidversioncompatiblelib;
/** Test-only Binder-state shape; never included in the production module DEX. */
public class CompatibleApis {
 public static boolean enabled; public static int writes;
 public CompatibleApis(android.content.Context context) {}
 public boolean isHdmiCecControlEnabled(){return enabled;}
 public void setHdmiCecControlEnabled(boolean value){writes++;enabled=value;}
}
