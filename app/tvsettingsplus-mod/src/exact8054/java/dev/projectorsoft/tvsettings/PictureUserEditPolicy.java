package dev.projectorsoft.tvsettings;

import java.util.Map;

/**
 * User-only picture editing on exact 8054. SDR User is zero; HDR User is the
 * minimum of the original mode family. The customer table must advertise it.
 *
 * This is only the preset guard. It does not prove the active HDMI/inputGroup,
 * HDR/PQ scope or a completed hardware write.
 */
final class PictureUserEditPolicy {
    private PictureUserEditPolicy() {}

    static boolean allows(String machineId, Map<String, Integer> state, String[][] customerModes) {
        return allows(machineId, state, customerModes, 0);
    }

    static boolean allows(String machineId, Map<String, Integer> state, String[][] customerModes, Integer userMode) {
        if (!"8054".equals(machineId) || state == null
                || userMode == null || !userMode.equals(state.get(PicturePanelState.MODE))
                || !OemCustomerOptions.valid(customerModes)) return false;
        for (String value : customerModes[1]) {
            if (userMode.toString().equals(value)) return true;
        }
        return false;
    }
}
