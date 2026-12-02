package dev.projectorsoft.tvsettings;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

/** Mock API results prove sequencing/rollback guards, never physical Deblocking. */
public class HiddenPictureProbeTest {
    static class Device implements HiddenPictureProbe.Backend {
        int value, rpc, packed = 65536, enabled, calls, contextReads;
        boolean nativeRoute = true, apply = true, changeSource, externalChange, throwsAfterSet;
        int rejectNext;
        String context = "MPEG|0/2/0";
        final List<Integer> writes = new ArrayList<>();
        @Override public int initialize() { calls++; return rpc; }
        @Override public boolean nativeBackend() { return nativeRoute; }
        @Override public int range() { return packed; }
        @Override public int enabled() { return enabled; }
        @Override public int get() { return value; }
        @Override public int set(int target) {
            writes.add(target); if (apply) value = target;
            if (changeSource) context = "HDMI2|0/2/0";
            if (throwsAfterSet) { throwsAfterSet = false; throw new IllegalStateException("partial native call"); }
            int rc = rejectNext; rejectNext = 0; return rc;
        }
        @Override public String context() {
            if (++contextReads == 4 && externalChange) value = 1;
            return context;
        }
    }
    static class Disk implements HiddenPictureProbe.Journal {
        Map<String, String> saved = new LinkedHashMap<>();
        int saves, failOn;
        boolean unreadable;
        @Override public Map<String, String> load() throws Exception {
            if (unreadable) throw new Exception("unreadable"); return new LinkedHashMap<>(saved);
        }
        @Override public boolean save(Map<String, String> report) {
            if (++saves == failOn) return false;
            saved = new LinkedHashMap<>(report); return true;
        }
    }
    private Map<String, String> run(Device d, Disk disk) { return new HiddenPictureProbe(d, disk).run(); }
    private void unconfirmed(Map<String, String> r) { assertNotEquals("true", r.get("transportConfirmed")); }

    @Test public void offOnOffReadsBothResultsAndPreservesOriginal() {
        Device d = new Device(); Disk disk = new Disk(); Map<String, String> r = run(d, disk);
        assertEquals(List.of(1, 0), d.writes); assertEquals(0, d.value);
        assertEquals("0", r.get("set1")); assertEquals("1", r.get("get1"));
        assertEquals("0", r.get("set0")); assertEquals("0", r.get("get0"));
        assertEquals("true", r.get("transportConfirmed")); assertEquals("false", r.get("hardwareVerified"));
        assertEquals("0", disk.saved.get("original"));
    }
    @Test public void initiallyOnDoesNotLeaveItOff() {
        Device d = new Device(); d.value = 1;
        Map<String, String> r = run(d, new Disk());
        assertEquals(List.of(0, 1), d.writes); assertEquals(1, d.value);
        assertEquals("1", r.get("original")); assertEquals("true", r.get("transportConfirmed"));
    }
    @Test public void rpcFailureDoesNotReachSetters() {
        for (int rc : new int[]{-1, -2, -4, 1}) {
            Device d = new Device(); d.rpc = rc;
            Map<String, String> r = run(d, new Disk());
            assertEquals("RPC_INIT_REJECTED", r.get("state")); assertTrue(d.writes.isEmpty()); unconfirmed(r);
        }
    }
    @Test public void emulatorSuccessCannotQualify() {
        Device d = new Device(); d.nativeRoute = false;
        Map<String, String> r = run(d, new Disk());
        assertEquals("EMULATOR_ROUTE", r.get("state")); assertTrue(d.writes.isEmpty()); unconfirmed(r);
    }
    @Test public void packedRangeUsesTheExactOemSignedHalfContract() {
        assertEquals(0, HiddenPictureProbe.minimum(65536)); assertEquals(1, HiddenPictureProbe.maximum(65536));
        assertEquals(-100, HiddenPictureProbe.minimum((100 << 16) | (0xffff & -100)));
        assertEquals(100, HiddenPictureProbe.maximum((100 << 16) | (0xffff & -100)));
        assertEquals(-2, HiddenPictureProbe.maximum((-2 << 16) | (0xffff & -4)));
    }
    @Test public void rangesAreNotGuessedAndNegativeCodesAreNotZeroValues() {
        for (int range : new int[]{-1, -2, -3, -4, 0, 1, 65537, 196608}) {
            Device d = new Device(); d.packed = range;
            Map<String, String> r = run(d, new Disk()); assertTrue(d.writes.isEmpty()); unconfirmed(r);
            if (range == -4) assertEquals("NOT_SUPPORTED", r.get("state"));
            if (range == -1) assertNotEquals("NOT_SUPPORTED", r.get("state"));
        }
    }
    @Test public void notEnabledAndUnsupportedDoNotProduceAnySetter() {
        for (int enabled : new int[]{1, -1, -4}) {
            Device d = new Device(); d.enabled = enabled;
            Map<String, String> r = run(d, new Disk()); assertTrue(d.writes.isEmpty()); unconfirmed(r);
        }
    }
    @Test public void unknownBaselineDoesNotBecomeOff() {
        for (int v : new int[]{-1, -4, 2}) {
            Device d = new Device(); d.value = v;
            Map<String, String> r = run(d, new Disk()); assertTrue(d.writes.isEmpty()); unconfirmed(r);
        }
    }
    @Test public void unknownSourceDoesNotWrite() {
        for (String source : new String[]{null, "", "  "}) {
            Device d = new Device(); d.context = source;
            Map<String, String> r = run(d, new Disk()); assertTrue(d.writes.isEmpty()); unconfirmed(r);
        }
    }
    @Test public void externalChangeBeforeSetIsNotOverwrittenOrReplayed() {
        Device d = new Device(); d.externalChange = true;
        Map<String, String> r = run(d, new Disk());
        assertTrue(d.writes.isEmpty()); assertEquals(1, d.value); unconfirmed(r);
    }
    @Test public void partialSetterFailureStillAttemptsOriginalInTheSameContext() {
        Device d = new Device(); d.rejectNext = -1;
        Map<String, String> r = run(d, new Disk());
        assertEquals(List.of(1, 0), d.writes); assertEquals(0, d.value);
        assertEquals("SET_REJECTED", r.get("state")); assertEquals("ORIGINAL_READ_BACK", r.get("restore")); unconfirmed(r);
    }
    @Test public void noActionIsNotPromotedToConfirmedTransport() {
        Device d = new Device(); d.rejectNext = 1;
        Map<String, String> r = run(d, new Disk()); assertEquals(0, d.value); unconfirmed(r);
    }
    @Test public void throwingSetterCanHaveChangedStateAndMustRestoreIt() {
        Device d = new Device(); d.throwsAfterSet = true;
        Map<String, String> r = run(d, new Disk());
        assertEquals(List.of(1, 0), d.writes); assertEquals(0, d.value); unconfirmed(r);
    }
    @Test public void echoMismatchCannotQualify() {
        Device d = new Device(); d.apply = false;
        Map<String, String> r = run(d, new Disk()); assertEquals(List.of(1), d.writes); unconfirmed(r);
    }
    @Test public void sourceChangeNeverRestoresIntoTheNewProfile() {
        Device d = new Device(); d.changeSource = true; Disk disk = new Disk();
        Map<String, String> r = run(d, disk);
        assertEquals(List.of(1), d.writes); assertEquals("RESTORE_PENDING", r.get("state"));
        assertEquals("PENDING_CONTEXT_CHANGED", r.get("restore")); unconfirmed(r);
        assertEquals("MPEG|0/2/0", disk.saved.get("context"));
    }
    @Test public void processRestartOrPageReentryDoesNotReplayEvenAnIncompleteJournal() {
        for (String phase : new String[]{"BEFORE_SET_1", "AFTER_SET_1", "BEFORE_RESTORE", "FINISHED"}) {
            Device d = new Device(); Disk disk = new Disk();
            disk.saved.put("phase", phase); disk.saved.put("original", "1"); disk.saved.put("probe", HiddenPictureProbe.ID);
            Map<String, String> before = new LinkedHashMap<>(disk.saved);
            assertEquals(before, run(d, disk)); assertEquals(0, d.calls);
            assertTrue(d.writes.isEmpty()); assertEquals(0, disk.saves); assertEquals(before, disk.saved);
        }
    }
    @Test public void unreadableJournalIsNotOverwritten() {
        Device d = new Device(); Disk disk = new Disk(); disk.unreadable = true;
        assertEquals("JOURNAL_UNREADABLE", run(d, disk).get("state"));
        assertEquals(0, d.calls); assertTrue(d.writes.isEmpty()); assertEquals(0, disk.saves);
    }
    @Test public void failedBaselineCommitPreventsTheFirstSetter() {
        Device d = new Device(); Disk disk = new Disk(); disk.failOn = 6;
        Map<String, String> r = run(d, disk); assertTrue(d.writes.isEmpty()); unconfirmed(r);
    }
    @Test public void finalJournalFailureDoesNotClaimSuccess() {
        Device d = new Device(); Disk disk = new Disk(); disk.failOn = 12;
        Map<String, String> r = run(d, disk);
        assertEquals("JOURNAL_ERROR", r.get("state")); unconfirmed(r); assertEquals(0, d.value);
    }
    private Disk interrupted() {
        Disk disk = new Disk();
        disk.saved.put("probe", HiddenPictureProbe.ID); disk.saved.put("key", HiddenPictureProbe.KEY);
        disk.saved.put("state", "TIMEOUT"); disk.saved.put("original", "0");
        disk.saved.put("context", "MPEG|0/2/0"); disk.saved.put("phase", "BEFORE_SET_1");
        return disk;
    }
    @Test public void explicitRecoveryWritesOnlyTheSavedBaselineAndDoesNotReplayTheProbe() {
        Device d = new Device(); d.value = 1; Disk disk = interrupted();
        Map<String,String> r = new HiddenPictureProbe(d,disk).recover();
        assertEquals(List.of(0),d.writes); assertEquals(0,d.value);
        assertEquals("RECOVERED",r.get("state")); assertEquals("0",disk.saved.get("original"));
        unconfirmed(r); assertFalse(HiddenPictureProbe.canRecover(r));
        assertEquals(r,new HiddenPictureProbe(d,disk).run()); assertEquals(List.of(0),d.writes);
    }
    @Test public void recoveryNeverUsesTheBaselineInAnotherSourceOrProfile() {
        Device d = new Device(); d.value = 1; d.context = "HDMI2|0/2/0";
        Map<String,String> r = new HiddenPictureProbe(d,interrupted()).recover();
        assertTrue(d.writes.isEmpty()); assertEquals(1,d.value); assertEquals("RESTORE_PENDING",r.get("state"));
    }
    @Test public void recoveryIsReadOnlyIfTheOriginalIsAlreadyPresent() {
        Device d = new Device(); Map<String,String> r = new HiddenPictureProbe(d,interrupted()).recover();
        assertTrue(d.writes.isEmpty()); assertEquals("RECOVERED",r.get("state")); unconfirmed(r);
    }
    @Test public void recoveryRequiresTheOriginalBooleanKeyAndContext() {
        for (String key : new String[]{"original","context","key"}) {
            Device d = new Device(); Disk disk = interrupted(); disk.saved.remove(key);
            assertFalse(HiddenPictureProbe.canRecover(disk.saved));
            new HiddenPictureProbe(d,disk).recover(); assertEquals(0,d.calls); assertTrue(d.writes.isEmpty());
        }
    }
    @Test public void recoveryRechecksTheNativeContractBeforeAnyWrite() {
        for (int reason = 0; reason < 3; reason++) {
            Device d = new Device(); d.value = 1;
            if(reason==0)d.rpc=-1; else if(reason==1)d.packed=196608; else d.enabled=-4;
            Map<String,String> r = new HiddenPictureProbe(d,interrupted()).recover();
            assertTrue(d.writes.isEmpty()); assertEquals("RESTORE_PENDING",r.get("state")); unconfirmed(r);
        }
    }
}
