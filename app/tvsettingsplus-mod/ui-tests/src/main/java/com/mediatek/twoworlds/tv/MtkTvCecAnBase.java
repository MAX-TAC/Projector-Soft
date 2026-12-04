package com.mediatek.twoworlds.tv;
/** Test-only driver shape; never included in the production module DEX. */
public class MtkTvCecAnBase {
 public static int calls,rc; public static boolean enabled;
 public MtkTvCecAnBase() {}
 public int setEarcEnable(boolean value){calls++;if(rc==0)enabled=value;return rc;}
}
