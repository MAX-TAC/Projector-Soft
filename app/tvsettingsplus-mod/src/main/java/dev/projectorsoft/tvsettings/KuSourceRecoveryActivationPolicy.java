package dev.projectorsoft.tvsettings;

/**
 * Fail-closed gate for transferring OEM thermal watchdog ownership.
 *
 * Values map to PackageManager.COMPONENT_ENABLED_STATE_* without importing
 * the Android framework, so it is regression-testable on a standard JVM.
 * Absence is authoritative only for a verified system-UID caller. Unknown or
 * filtered queries must never activate a competing watchdog.
 */
public final class KuSourceRecoveryActivationPolicy {
    public static final int DEFAULT=0;
    public static final int ENABLED=1;
    public static final int DISABLED=2;
    public static final int DISABLED_USER=3;
    public static final int DISABLED_UNTIL_USED=4;

    private KuSourceRecoveryActivationPolicy() {}

    public static boolean explicitlyDisabled(int componentEnabledState) {
        return componentEnabledState==DISABLED ||
               componentEnabledState==DISABLED_USER;
    }

    // Board support is an implementation scope, not a hardware validation claim.
    private static final boolean ALLOW_8054 = true;

    public static boolean automaticRecoveryAllowed(String machineId,int componentEnabledState) {
        boolean enabledBoard = "8052".equals(machineId)
                || (ALLOW_8054 && "8054".equals(machineId));
        return enabledBoard && explicitlyDisabled(componentEnabledState);
    }

    public static boolean automaticRecoveryAllowed(String machineId,int state,
            boolean packageAbsent,boolean authoritativeSystemCaller) {
        if(!authoritativeSystemCaller)return false;
        if(packageAbsent)return "8052".equals(machineId)
                || (ALLOW_8054 && "8054".equals(machineId));
        return automaticRecoveryAllowed(machineId,state);
    }
}

