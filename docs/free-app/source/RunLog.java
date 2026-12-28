package o;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Process;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** 运行日志：详细记录启动、页面、网络、图标加载与异常，支持打包分享。 */
public final class RunLog {
    public static final String AUTHORITY = "com.oddstep.smartisaniconhub.logprovider";
    public static final String MAIL_TO = "1435568047@qq.com";
    public static final String PREFS = "iconhub_runlog";
    public static final String KEY_ENABLED = "enabled";
    private static final String LOG_DIR = "run_logs";
    private static final String SHARE_DIR = "logshare";
    private static final long MAX_LOG_BYTES = 4L * 1024 * 1024;
    private static final int KEEP_LOGS = 7;

    private static final Object LOCK = new Object();
    private static volatile Context APP;
    private static volatile boolean installed;
    private static final long BOOT_MS = System.currentTimeMillis();

    private RunLog() { }

    // ---------- 开关 ----------

    public static SharedPreferences prefs(Context c) {
        if (c == null) c = ctx();
        if (c == null) return null;
        try {
            return c.getApplicationContext().getSharedPreferences(PREFS, 0);
        } catch (Throwable t) {
            try { return c.getSharedPreferences(PREFS, 0); } catch (Throwable t2) { return null; }
        }
    }

    public static boolean isEnabled(Context c) {
        try {
            SharedPreferences sp = prefs(c);
            return sp == null || sp.getBoolean(KEY_ENABLED, true);
        } catch (Throwable t) {
            return true;
        }
    }

    public static void setEnabled(Context c, boolean enabled) {
        try {
            SharedPreferences sp = prefs(c);
            if (sp != null) sp.edit().putBoolean(KEY_ENABLED, enabled).apply();
            log("RunLog", "记录运行日志开关：" + (enabled ? "开启" : "关闭"));
        } catch (Throwable t) { }
    }

    private static Context ctx() {
        Context c = APP;
        if (c != null) return c;
        try {
            if (IconPick.ctx() != null) return IconPick.ctx();
        } catch (Throwable t) { }
        return null;
    }

    // ---------- 初始化 ----------

    /** 在 Application.onCreate 最早期调用。 */
    public static void init(Context c) {
        if (c == null) return;
        Context app;
        try {
            app = c.getApplicationContext();
        } catch (Throwable t) {
            app = c;
        }
        if (app == null) app = c;
        APP = app;
        if (installed) return;
        installed = true;
        try {
            log("App", "process start pid=" + Process.myPid() + " log=" + logDir(app).getAbsolutePath());
            log("Device", deviceInfo(app));
            trimOldLogs(app);
        } catch (Throwable t) { }
    }

    public static String deviceInfo(Context c) {
        StringBuilder sb = new StringBuilder();
        try {
            String ver = "?";
            long code = 0;
            if (c != null) {
                try {
                    PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
                    ver = pi.versionName == null ? "?" : pi.versionName;
                    code = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
                } catch (Throwable t) { }
            }
            sb.append("appVersion=").append(ver).append("(").append(code).append(")");
            sb.append(" package=").append(c != null ? c.getPackageName() : "?");
            sb.append(" android=").append(Build.VERSION.RELEASE).append("(sdk ").append(Build.VERSION.SDK_INT).append(")");
            sb.append(" brand=").append(Build.BRAND).append(" model=").append(Build.MODEL);
            sb.append(" abi=").append(Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "?");
            sb.append(" locale=").append(Locale.getDefault());
        } catch (Throwable t) {
            sb.append("deviceInfoError=").append(t);
        }
        return sb.toString();
    }

    // ---------- 日志写入 ----------

    private static File logDir(Context c) {
        File d = new File(c.getFilesDir(), LOG_DIR);
        if (!d.isDirectory()) d.mkdirs();
        return d;
    }

    private static File todayFile(Context c) {
        SimpleDateFormat day = new SimpleDateFormat("yyyyMMdd", Locale.US);
        return new File(logDir(c), "run-" + day.format(new Date()) + ".log");
    }

    public static void log(String tag, String msg) {
        log(ctx(), tag, msg);
    }

    public static void log(Context context, String tag, String msg) {
        Context c = context != null ? context : ctx();
        if (c == null) return;
        try {
            if (!isEnabled(c)) return;
            String line;
            synchronized (LOCK) {
                SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US);
                line = fmt.format(new Date()) + " [" + Process.myPid() + "/" + Thread.currentThread().getId() + "] ["
                        + (tag == null ? "?" : tag) + "] " + (msg == null ? "" : msg);
            }
            try { Log.i("IconHubRun", tag + ": " + msg); } catch (Throwable t) { }
            synchronized (LOCK) {
                File f = todayFile(c);
                if (f.length() > MAX_LOG_BYTES) {
                    File old = new File(logDir(c), f.getName() + ".old");
                    if (old.exists()) old.delete();
                    f.renameTo(old);
                }
                FileOutputStream fos = new FileOutputStream(f, true);
                try {
                    fos.write((line + "\n").getBytes(StandardCharsets.UTF_8));
                    fos.flush();
                } finally {
                    try { fos.close(); } catch (Throwable t) { }
                }
            }
        } catch (Throwable t) { }
    }

    public static void logThrowable(String tag, Throwable t) {
        if (t == null) return;
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("异常 ").append(t.getClass().getName()).append(": ").append(t.getMessage());
            StackTraceElement[] st = t.getStackTrace();
            if (st != null) {
                for (int i = 0; i < st.length && i < 24; i++) sb.append("\n    at ").append(st[i]);
            }
            Throwable cause = t.getCause();
            if (cause != null && cause != t) {
                sb.append("\n  caused by ").append(cause.getClass().getName()).append(": ").append(cause.getMessage());
                StackTraceElement[] cs = cause.getStackTrace();
                if (cs != null) {
                    for (int i = 0; i < cs.length && i < 12; i++) sb.append("\n    at ").append(cs[i]);
                }
            }
            log(tag, sb.toString());
        } catch (Throwable ignored) { }
    }

    private static void trimOldLogs(Context c) {
        try {
            File dir = logDir(c);
            File[] files = dir.listFiles();
            if (files == null || files.length <= KEEP_LOGS) return;
            List<File> logs = new ArrayList<File>();
            for (File f : files) {
                if (f != null && f.isFile() && f.getName().startsWith("run-")) logs.add(f);
            }
            if (logs.size() <= KEEP_LOGS) return;
            CollectionsSortByModified(logs);
            for (int i = 0; i < logs.size() - KEEP_LOGS; i++) logs.get(i).delete();
        } catch (Throwable t) { }
    }

    private static void CollectionsSortByModified(List<File> list) {
        java.util.Collections.sort(list, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                return Long.compare(a.lastModified(), b.lastModified());
            }
        });
    }

    // ---------- 统计信息 ----------

    public static long totalLogBytes(Context c) {
        long total = 0;
        try {
            Context ctx = c != null ? c : ctx();
            if (ctx == null) return 0;
            File[] files = logDir(ctx).listFiles();
            if (files != null) for (File f : files) if (f.isFile()) total += f.length();
        } catch (Throwable t) { }
        return total;
    }

    public static String statsText(Context c) {
        try {
            Context ctx = c != null ? c : ctx();
            long bytes = totalLogBytes(ctx);
            File f = ctx != null ? todayFile(ctx) : null;
            String when = f != null && f.isFile()
                    ? new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(f.lastModified()))
                    : "暂无日志";
            String size = bytes < 1024 ? (bytes + " B") : (bytes < 1024 * 1024 ? (bytes / 1024 + " KB") : String.format(Locale.US, "%.1f MB", bytes / 1048576f));
            return "当前日志 " + size + " · 最近写入 " + when;
        } catch (Throwable t) {
            return "";
        }
    }

    // ---------- 打包与分享 ----------

    public static File exportZip(Context c) {
        Context context = c != null ? c : ctx();
        if (context == null) return null;
        try {
            File shareDir = new File(context.getCacheDir(), SHARE_DIR);
            if (!shareDir.isDirectory()) shareDir.mkdirs();
            trimOldZips(shareDir);
            String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
            File zip = new File(shareDir, "SmartisanIconHub-logs-" + stamp + ".zip");
            ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zip));
            try {
                // 设备与版本信息
                StringBuilder info = new StringBuilder();
                info.append("SmartisanIconHub 运行日志\n");
                info.append("导出时间: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date())).append("\n");
                info.append("进程启动: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(BOOT_MS))).append("\n");
                info.append("设备信息: ").append(deviceInfo(context)).append("\n");
                info.append("记录运行日志开关: ").append(isEnabled(context) ? "开启" : "关闭").append("\n");
                putBytes(zos, "device-info.txt", info.toString().getBytes(StandardCharsets.UTF_8));

                // 运行日志
                File dir = logDir(context);
                File[] logs = dir.listFiles();
                int count = 0;
                if (logs != null) {
                    Arrays.sort(logs, new Comparator<File>() {
                        @Override public int compare(File a, File b) {
                            return a.getName().compareTo(b.getName());
                        }
                    });
                    for (File f : logs) {
                        if (f == null || !f.isFile()) continue;
                        if (f.length() > 8L * 1024 * 1024) continue;
                        putFile(zos, "run_logs/" + f.getName(), f);
                        count++;
                    }
                }

                // 崩溃日志
                File crash = new File(context.getFilesDir(), "iconhub-crash-v11.log");
                if (crash.isFile() && crash.length() < 8L * 1024 * 1024) putFile(zos, "crash/iconhub-crash-v11.log", crash);

                // 其它日志类文件（诊断等）
                File[] extra = context.getFilesDir().listFiles();
                if (extra != null) {
                    for (File f : extra) {
                        if (f == null || !f.isFile()) continue;
                        String n = f.getName().toLowerCase(Locale.US);
                        if (n.endsWith(".log") && f.length() < 4L * 1024 * 1024) {
                            putFile(zos, "other_logs/" + f.getName(), f);
                        }
                    }
                }

                putBytes(zos, "summary.txt", ("日志文件数: " + count + "\n").getBytes(StandardCharsets.UTF_8));
            } finally {
                try { zos.close(); } catch (Throwable t) { }
            }
            log("Share", "日志打包完成: " + zip.getName() + " (" + zip.length() + " bytes)");
            return zip;
        } catch (Throwable t) {
            logThrowable("Share", t);
            return null;
        }
    }

    private static void trimOldZips(File dir) {
        try {
            File[] files = dir.listFiles();
            if (files == null || files.length <= 3) return;
            List<File> zips = new ArrayList<File>();
            for (File f : files) if (f != null && f.isFile() && f.getName().endsWith(".zip")) zips.add(f);
            if (zips.size() <= 3) return;
            CollectionsSortByModified(zips);
            for (int i = 0; i < zips.size() - 3; i++) zips.get(i).delete();
        } catch (Throwable t) { }
    }

    private static void putFile(ZipOutputStream zos, String name, File file) {
        InputStream in = null;
        try {
            zos.putNextEntry(new ZipEntry(name));
            in = new FileInputStream(file);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) zos.write(buf, 0, n);
            zos.closeEntry();
        } catch (Throwable t) {
        } finally {
            try { if (in != null) in.close(); } catch (Throwable t) { }
        }
    }

    private static void putBytes(ZipOutputStream zos, String name, byte[] data) {
        try {
            zos.putNextEntry(new ZipEntry(name));
            zos.write(data);
            zos.closeEntry();
        } catch (Throwable t) { }
    }

    public static void shareLogs(Activity act) {
        if (act == null) return;
        try {
            log("Share", "用户触发打包分享日志");
            final File zip = exportZip(act);
            if (zip == null) {
                android.widget.Toast.makeText(act, "打包日志失败", android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            Uri uri = Uri.parse("content://" + AUTHORITY + "/logs/" + Uri.encode(zip.getName()));
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("application/zip");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_EMAIL, new String[]{MAIL_TO});
            send.putExtra(Intent.EXTRA_SUBJECT, "SmartisanIconHub 运行日志");
            send.putExtra(Intent.EXTRA_TEXT, "附件为 SmartisanIconHub 运行日志，便于排查问题。");
            try {
                send.setClipData(ClipData.newRawUri("SmartisanIconHub 运行日志", uri));
            } catch (Throwable t) { }
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(send, "打包分享日志");
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(chooser);
        } catch (Throwable t) {
            logThrowable("Share", t);
            try {
                android.widget.Toast.makeText(act, "分享失败：" + t.getMessage(), android.widget.Toast.LENGTH_SHORT).show();
            } catch (Throwable ignored) { }
        }
    }
}
