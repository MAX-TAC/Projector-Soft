package dev.projectorsoft.tvsettings;

import android.content.Context;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.util.LinkedHashMap;
import java.util.Iterator;
import java.util.Map;
import org.json.JSONObject;

/** Durable one-shot result. Fresh disk reads avoid cross-process SharedPreferences caches. */
final class HiddenPictureProbeStore implements HiddenPictureProbe.Journal {
    private final Context context;
    private final AtomicFile file;
    HiddenPictureProbeStore(Context context) {
        this.context = context;
        file = new AtomicFile(new File(context.getFilesDir(), "deblocking-apk-v1.json"));
    }
    File lockFile() { return new File(context.getFilesDir(), "deblocking-apk-v1.lock"); }
    Map<String, String> display() throws Exception {
        // AtomicFile.openRead can repair/delete temporary files. Never read it
        // while the other process owns a probe, not even to update a summary.
        try (RandomAccessFile lock = new RandomAccessFile(lockFile(), "rw")) {
            try (FileLock held = lock.getChannel().tryLock()) {
                if (held == null) return java.util.Collections.singletonMap("state", "RUNNING");
                return load();
            } catch (java.nio.channels.OverlappingFileLockException busy) {
                return java.util.Collections.singletonMap("state", "RUNNING");
            }
        }
    }
    @Override public synchronized Map<String, String> load() throws Exception {
        byte[] bytes;
        try { bytes = file.readFully(); }
        catch (FileNotFoundException absent) {
            if (file.getBaseFile().exists()) throw absent;
            return new LinkedHashMap<>();
        }
        if (bytes.length > 32768) throw new IllegalStateException("Oversized probe journal");
        JSONObject data = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
        Map<String, String> result = new LinkedHashMap<>();
        for (Iterator<String> keys = data.keys(); keys.hasNext();) {
            String key = keys.next(); result.put(key, data.getString(key));
        }
        if (!HiddenPictureProbe.ID.equals(result.get("probe"))) throw new IllegalStateException("Unexpected journal");
        return result;
    }
    @Override public synchronized boolean save(Map<String, String> values) {
        FileOutputStream out = null;
        try {
            Map<String, String> record = new LinkedHashMap<>(values);
            record.put("probe", HiddenPictureProbe.ID);
            record.put("package", context.getPackageName());
            record.put("uid", String.valueOf(android.os.Process.myUid()));
            record.put("pid", String.valueOf(android.os.Process.myPid()));
            record.put("versionCode", String.valueOf(context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0).getLongVersionCode()));
            out = file.startWrite();
            out.write(new JSONObject(record).toString().getBytes(StandardCharsets.UTF_8));
            file.finishWrite(out); return true;
        } catch (Exception failure) {
            if (out != null) file.failWrite(out);
            return false;
        }
    }
}
