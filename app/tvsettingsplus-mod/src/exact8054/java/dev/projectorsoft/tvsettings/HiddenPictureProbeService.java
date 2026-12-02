package dev.projectorsoft.tvsettings;

import android.app.Application;
import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Process;
import android.os.UserManager;
import android.util.Log;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;

/** Private, explicit, non-sticky probe process. Never touches TimeService or a vendor process. */
public final class HiddenPictureProbeService extends Service {
    static final String ACTION = "dev.projectorsoft.tvsettings.PROBE_DEBLOCKING_ONCE";
    static final String RESTORE = "dev.projectorsoft.tvsettings.RESTORE_DEBLOCKING_BASELINE";
    static final String SUFFIX = ":hidden_picture_probe";
    static final int TIMEOUT_MS = 20000;
    private final AtomicBoolean started = new AtomicBoolean();
    private final AtomicBoolean finished = new AtomicBoolean();
    private final Handler timer = new Handler(Looper.getMainLooper());

    static boolean allowed(int uid, String process, String ownPackage, boolean unlocked, String machine) {
        return uid == 1000 && "com.android.tv.settings".equals(ownPackage)
                && (ownPackage + SUFFIX).equals(process) && unlocked && "8054".equals(machine);
    }
    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        UserManager users = getSystemService(UserManager.class);
        if (intent == null || !(ACTION.equals(intent.getAction()) || RESTORE.equals(intent.getAction())) || users == null
                || !allowed(Process.myUid(), Application.getProcessName(), getPackageName(),
                            users.isUserUnlocked(), OemHdmiPortInfo.machineId())) {
            Log.w("TvSettingsPlusMOD", "DEBLOCKING launch rejected: process/UID/action/unlock/device");
            stopSelf(startId); return START_NOT_STICKY;
        }
        if (started.compareAndSet(false, true))
            new Thread(() -> runProbe(RESTORE.equals(intent.getAction())), "DeblockingProbe").start();
        return START_NOT_STICKY;
    }
    private void runProbe(boolean recover) {
        HiddenPictureProbeStore store = new HiddenPictureProbeStore(this);
        Runnable timeout = () -> {
            if (finished.get()) return;
            // This branch is armed ONLY after allowed() verified our private process.
            // Native/Binder calls cannot be reliably cancelled by Thread.interrupt().
            try {
                Map<String, String> result = new LinkedHashMap<>(store.load());
                if (result.isEmpty()) result.put("probe", HiddenPictureProbe.ID);
                result.put("state", "TIMEOUT"); result.put("transportConfirmed", "false");
                result.put("restore", result.containsKey("original") ? "PENDING_TIMEOUT" : "NOT_ATTEMPTED");
                store.save(result); log(result);
            } catch (Exception error) { Log.e("TvSettingsPlusMOD", "DEBLOCKING timeout journal unavailable"); }
            Process.killProcess(Process.myPid());
        };
        try (RandomAccessFile handle = new RandomAccessFile(store.lockFile(), "rw");
             FileLock held = handle.getChannel().tryLock()) {
            if (held == null) { Log.w("TvSettingsPlusMOD", "DEBLOCKING another probe owns the journal"); return; }
            // Timeout/journal ownership must precede any RPC/JNI call.
            timer.postDelayed(timeout, TIMEOUT_MS);
            HiddenPictureProbe probe = new HiddenPictureProbe(new HiddenPictureOemBackend(this), store);
            Map<String, String> result = recover ? probe.recover() : probe.run();
            log(result);
        } catch (Exception | LinkageError failure) {
            Log.e("TvSettingsPlusMOD", "DEBLOCKING probe failed: " + failure.getClass().getName());
        } finally {
            finished.set(true); timer.removeCallbacks(timeout); stopSelf();
        }
    }
    private static void log(Map<String, String> result) {
        Log.i("TvSettingsPlusMOD", "DEBLOCKING " + new JSONObject(result));
    }
}
