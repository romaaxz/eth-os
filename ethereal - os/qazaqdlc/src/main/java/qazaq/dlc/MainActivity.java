package qazaq.dlc;

import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import java.io.*;

public class MainActivity extends Activity {
    private static final String TAG = "QazaqDLC";
    private static final String GAME_PKG = "com.neshurick.standknife";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        new Thread(() -> {
            try {
                int pid = findPid(GAME_PKG);
                if (pid <= 0) { Log.e(TAG, "StandKnife not running"); return; }

                // копируем .so из APK в /data/local/tmp
                String soPath = extractSo("libqazaqdlc.so");
                if (soPath == null) { Log.e(TAG, "extract failed"); return; }

                // вызываем нативный inject
                System.loadLibrary("inject");
                int rc = nativeInject(pid, soPath);
                Log.i(TAG, "inject pid=" + pid + " so=" + soPath + " rc=" + rc);
            } catch (Throwable t) {
                Log.e(TAG, "err", t);
            } finally {
                finish();
            }
        }).start();
    }

    private int findPid(String pkg) {
        File[] procs = new File("/proc").listFiles();
        if (procs == null) return -1;
        for (File f : procs) {
            if (!f.getName().matches("\\d+")) continue;
            try (BufferedReader br = new BufferedReader(new FileReader(new File(f, "cmdline")))) {
                String line = br.readLine();
                if (line != null && line.contains(pkg)) return Integer.parseInt(f.getName());
            } catch (Exception ignored) {}
        }
        return -1;
    }

    private String extractSo(String name) {
        try {
            String out = "/data/local/tmp/" + name;
            try (InputStream in = getAssets().open("arm64/" + name);
                 OutputStream os = new FileOutputStream(out)) {
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            }
            new File(out).setExecutable(true, false);
            return out;
        } catch (Exception e) { Log.e(TAG, "extract", e); return null; }
    }

    private native int nativeInject(int pid, String soPath);
}
