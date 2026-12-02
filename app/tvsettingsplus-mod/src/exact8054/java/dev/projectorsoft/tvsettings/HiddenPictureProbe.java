package dev.projectorsoft.tvsettings;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** One explicit Deblocking experiment, never a boot/startup policy or a support guess. */
final class HiddenPictureProbe {
    static final String KEY = "g_video__vid_deblocking";
    static final String ID = "deblocking-apk-v1";
    interface Backend {
        int initialize() throws Exception;
        boolean nativeBackend() throws Exception;
        int range() throws Exception;
        int enabled() throws Exception;
        int get() throws Exception;
        int set(int value) throws Exception;
        String context() throws Exception;
    }
    interface Journal {
        Map<String, String> load() throws Exception;
        boolean save(Map<String, String> values) throws Exception;
    }
    static int minimum(int packed) { return (short) (packed & 0xffff); }
    static int maximum(int packed) { return (short) (packed >>> 16); }

    private final Backend backend;
    private final Journal journal;
    private final Map<String, String> report = new LinkedHashMap<>();
    private Integer original;
    private String source;
    private boolean attemptedWrite;

    HiddenPictureProbe(Backend backend, Journal journal) { this.backend = backend; this.journal = journal; }
    private void save(String phase) throws Exception {
        report.put("phase", phase);
        if (!journal.save(new LinkedHashMap<>(report))) throw new IllegalStateException("journal commit failed");
    }
    private boolean stable(int expected) throws Exception {
        return source != null && !source.trim().isEmpty()
                && Objects.equals(source, backend.context()) && backend.get() == expected
                && Objects.equals(source, backend.context());
    }
    private boolean transition(int expected, int target) throws Exception {
        if (!stable(expected)) { report.put("state", "STALE_CONTEXT_OR_VALUE"); return false; }
        // Persist baseline and intent BEFORE a setter, including a setter that throws/hangs.
        save("BEFORE_SET_" + target);
        attemptedWrite = true;
        int rc = backend.set(target);
        report.put("set" + target, String.valueOf(rc));
        save("AFTER_SET_" + target);
        int read = backend.get();
        report.put("get" + target, String.valueOf(read));
        save("AFTER_GET_" + target);
        if (rc != 0) { report.put("state", rc == -4 ? "NOT_SUPPORTED" : "SET_REJECTED"); return false; }
        if (read != target || !Objects.equals(source, backend.context())) {
            report.put("state", "READBACK_OR_CONTEXT_MISMATCH"); return false;
        }
        return true;
    }
    private boolean restore() {
        if (!attemptedWrite || original == null) return true;
        try {
            if (!Objects.equals(source, backend.context())) {
                report.put("restore", "PENDING_CONTEXT_CHANGED"); return false;
            }
            int current = backend.get();
            if (current == original && Objects.equals(source, backend.context())) {
                report.put("restore", "ORIGINAL_READ_BACK"); return true;
            }
            if ((current != 0 && current != 1) || !Objects.equals(source, backend.context())) {
                report.put("restore", "PENDING_UNKNOWN_STATE"); return false;
            }
            save("BEFORE_RESTORE");
            int rc = backend.set(original);
            report.put("restoreRc", String.valueOf(rc));
            int read = backend.get();
            report.put("restoreReadback", String.valueOf(read));
            boolean ok = rc == 0 && read == original && Objects.equals(source, backend.context());
            report.put("restore", ok ? "ORIGINAL_READ_BACK" : "PENDING_FAILED");
            return ok;
        } catch (Exception | LinkageError failure) {
            report.put("restore", "PENDING_EXCEPTION"); return false;
        }
    }
    static boolean canRecover(Map<String, String> saved) {
        if (saved == null || !ID.equals(saved.get("probe")) || !KEY.equals(saved.get("key"))) return false;
        String context = saved.get("context"), original = saved.get("original");
        if (context == null || context.trim().isEmpty() || "UNKNOWN".equals(context)
                || !("0".equals(original) || "1".equals(original))) return false;
        return "STARTED".equals(saved.get("state")) || "TIMEOUT".equals(saved.get("state"))
                || "RESTORE_PENDING".equals(saved.get("state"));
    }
    /** Explicit recovery is separate from the one-shot experiment. Never called on page entry. */
    Map<String, String> recover() {
        try {
            Map<String, String> saved = journal.load();
            if (!canRecover(saved)) return saved == null ? new LinkedHashMap<>() : saved;
            report.putAll(saved);
        } catch (Exception unreadable) {
            report.put("state", "JOURNAL_UNREADABLE"); return report;
        }
        original = Integer.valueOf(report.get("original")); source = report.get("context");
        report.put("state", "RESTORE_PENDING"); report.put("transportConfirmed", "false");
        report.put("restore", "PENDING_EXPLICIT_RECOVERY");
        try {
            save("BEFORE_RECOVERY_RPC");
            int rc = backend.initialize(); report.put("recoveryRpc", String.valueOf(rc));
            if (rc != 0 || !backend.nativeBackend()) return report;
            int range = backend.range(), enabled = backend.enabled();
            report.put("recoveryRange", String.valueOf(range)); report.put("recoveryEnabled", String.valueOf(enabled));
            if (minimum(range) != 0 || maximum(range) != 1 || enabled != 0) return report;
            attemptedWrite = true;
            if (restore()) report.put("state", "RECOVERED");
        } catch (Exception | LinkageError failed) {
            report.put("recoveryError", failed.getClass().getName());
        } finally {
            try { save("FINISHED"); }
            catch (Exception failed) { report.put("state", "JOURNAL_ERROR"); }
        }
        return report;
    }
    Map<String, String> run() {
        // Never overwrite a durable baseline on re-entry, timeout, or read failure.
        try {
            Map<String, String> existing = journal.load();
            if (existing != null && !existing.isEmpty()) return new LinkedHashMap<>(existing);
        } catch (Exception unreadable) {
            report.put("state", "JOURNAL_UNREADABLE"); return report;
        }
        boolean passed = false;
        try {
            report.put("probe", ID); report.put("key", KEY); report.put("state", "STARTED");
            report.put("hardwareVerified", "false");
            save("BEFORE_RPC_INIT");
            int rc = backend.initialize(); report.put("rpc_init", String.valueOf(rc));
            if (rc != 0) { report.put("state", "RPC_INIT_REJECTED"); return report; }
            save("BEFORE_NATIVE_CHECK");
            if (!backend.nativeBackend()) { report.put("state", "EMULATOR_ROUTE"); return report; }
            save("BEFORE_RANGE");
            int packed = backend.range(); report.put("minmax", String.valueOf(packed));
            report.put("min", String.valueOf(minimum(packed)));
            report.put("max", String.valueOf(maximum(packed)));
            // Exact OEM signed halves; no speculative 2/3/out-of-range writes.
            if (minimum(packed) != 0 || maximum(packed) != 1) {
                report.put("state", packed == -4 ? "NOT_SUPPORTED" : "BOOLEAN_RANGE_NOT_CONFIRMED"); return report;
            }
            save("BEFORE_ENABLED");
            int enabled = backend.enabled(); report.put("enabled", String.valueOf(enabled));
            // TVSettingConfig.isConfigEnabled(String)Z uses native rc == 0,
            // not a Boolean 1. Keep the raw value in the diagnostic record.
            if (enabled != 0) { report.put("state", enabled == -4 ? "NOT_SUPPORTED" : "CONFIG_NOT_ENABLED"); return report; }
            save("BEFORE_BASELINE");
            source = backend.context(); original = backend.get();
            report.put("original", String.valueOf(original)); report.put("context", source == null ? "UNKNOWN" : source);
            if ((original != 0 && original != 1) || !stable(original)) {
                report.put("state", "BASELINE_OR_CONTEXT_UNKNOWN"); return report;
            }
            // OFF→ON→OFF, or ON→OFF→ON: preserve the owner's ORIGINAL value.
            passed = transition(original, 1 - original) && transition(1 - original, original);
        } catch (Exception | LinkageError failure) {
            Throwable root = failure;
            for (int i = 0; i < 8 && root.getCause() != null && root.getCause() != root; i++) root = root.getCause();
            report.put("state", "EXCEPTION"); report.put("error", root.getClass().getName());
            String message = String.valueOf(root.getMessage());
            report.put("errorMessage", message.substring(0, Math.min(message.length(), 300)));
        } finally {
            // A rejected/throwing setter can still have changed native state.
            boolean restored = restore();
            report.put("transportConfirmed", String.valueOf(passed && restored));
            if (passed) report.put("state", restored ? "TRANSPORT_CONFIRMED" : "RESTORE_PENDING");
            if (attemptedWrite && !restored) report.put("state", "RESTORE_PENDING");
            try { save("FINISHED"); }
            catch (Exception failure) {
                report.put("state", "JOURNAL_ERROR"); report.put("transportConfirmed", "false");
            }
        }
        return report;
    }
}
