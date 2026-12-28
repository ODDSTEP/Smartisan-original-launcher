package o;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * 云端图标本地缓存下载器。
 * 支持：
 * 1. 已下载且校验通过的图标直接跳过（不会重复下载）；
 * 2. 单文件断点续传（.part 临时文件 + HTTP Range）；
 * 3. 任务中断后记录 pending，下次打开应用自动继续下载剩余图标。
 */
public final class IconCache {
    private static final String PREFS = "iconhub_local_icon_cache";
    private static final String CHANNEL = "iconhub_icon_cache";
    private static final int NOTIFY_ID = 0x2766;
    private static final String TAG = "IconHubIconCache";
    private static final String BASE_RAW = "https://raw.githubusercontent.com/ODDSTEP/smartisan-icons-v2/main/icons/";
    private static final String[] BASES = new String[]{
            BASE_RAW,
            "https://gh-proxy.com/" + BASE_RAW
    };
    private static final String KEY_INDEX_SHA = "index_sha256";
    private static final String KEY_PREFIX_SHA = "sha_";
    private static final String KEY_PENDING = "download_pending";
    private static final String KEY_PENDING_MODE = "download_pending_mode";

    private static final int RESULT_OK = 1;
    private static final int RESULT_FAIL = 0;
    private static final int RESULT_RANGE_INVALID = -1;

    private static volatile boolean running = false;

    private IconCache() {
    }

    public static void checkUpdates(Context context) {
        start(context, true);
    }

    public static void downloadAll(Context context) {
        start(context, false);
    }

    /**
     * 应用启动时调用：若上次下载任务未完成，自动继续（已下完的会跳过，未完成的续传）。
     */
    public static void resumeIfNeeded(Context context) {
        if (context == null) {
            return;
        }
        try {
            SharedPreferences sp = context.getApplicationContext().getSharedPreferences(PREFS, 0);
            if (!sp.getBoolean(KEY_PENDING, false)) {
                return;
            }
            boolean incremental = sp.getBoolean(KEY_PENDING_MODE, false);
            start(context, incremental);
        } catch (Throwable t) {
            Log.w(TAG, "resume failed", t);
        }
    }

    private static synchronized void start(Context context, final boolean incremental) {
        if (context == null || running) {
            return;
        }
        running = true;
        final Context app = context.getApplicationContext();
        try {
            app.getSharedPreferences(PREFS, 0).edit()
                    .putBoolean(KEY_PENDING, true)
                    .putBoolean(KEY_PENDING_MODE, incremental)
                    .apply();
        } catch (Throwable ignored) {
        }
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    execute(app, incremental);
                } catch (Throwable e) {
                    Log.e(TAG, "任务失败", e);
                    notifyDone(app, "图标缓存任务失败: " + e + "，下次打开将自动重试", 0, 0, 0);
                } finally {
                    running = false;
                }
            }
        }, TAG);
        thread.start();
    }

    private static void execute(Context app, boolean incremental) throws Exception {
        initChannel(app);
        String title = incremental ? "检查云端图标更新" : "下载云端全部图标";
        notifyProgress(app, title, 0, 0, 0);

        SharedPreferences sp = app.getSharedPreferences(PREFS, 0);
        SharedPreferences.Editor editor = sp.edit();

        byte[] indexBytes = fetchBytes("index.json");
        if (indexBytes == null || indexBytes.length == 0) {
            // 保留 pending 标记，下次打开自动重试
            notifyDone(app, "无法获取云端图标索引，下次打开将自动重试", 0, 0, 0);
            return;
        }
        String indexText = new String(indexBytes, Charset.forName("UTF-8"));
        String indexSha = sha256(indexBytes);

        String oldIndexSha = sp.getString(KEY_INDEX_SHA, "");
        if (incremental && indexSha.equals(oldIndexSha)) {
            clearPending(editor);
            editor.apply();
            notifyDone(app, "云端图标无更新，已是最新", 0, 0, 0);
            return;
        }

        List<Item> items = parseIndex(indexText);
        if (items.isEmpty()) {
            notifyDone(app, "云端索引为空或解析失败", 0, 0, 0);
            return;
        }

        File dir = new File(app.getFilesDir(), "online_icons_v2");
        if (!dir.exists()) {
            dir.mkdirs();
        }

        List<Item> todo = new ArrayList<Item>();
        int already = 0;
        for (Item item : items) {
            File file = cacheFile(dir, item.sourceId);
            String recorded = sp.getString(KEY_PREFIX_SHA + item.sourceId, "");
            boolean done = false;
            if (file.isFile() && file.length() > 0) {
                if (item.bytes > 0 && file.length() == item.bytes && item.sha256.equalsIgnoreCase(recorded)) {
                    // 快速路径：记录与大小都匹配
                    done = true;
                } else {
                    // 以实际文件内容为准，避免已下载但因进程中断没写入记录而重复下载
                    String actual = sha256File(file);
                    if (item.sha256.equalsIgnoreCase(actual)) {
                        done = true;
                        editor.putString(KEY_PREFIX_SHA + item.sourceId, item.sha256);
                    }
                }
            }
            if (done) {
                already++;
                File part = partFile(file);
                if (part.isFile()) {
                    part.delete();
                }
            } else {
                todo.add(item);
            }
        }
        editor.apply();

        if (todo.isEmpty()) {
            editor.putString(KEY_INDEX_SHA, indexSha);
            clearPending(editor);
            editor.apply();
            notifyDone(app, "已是最新，无需下载", already, already, 0);
            return;
        }

        int total = todo.size();
        int progress = 0;
        int success = 0;
        int failed = 0;
        int consecutiveFailed = 0;
        String workTitle = incremental ? "检查并更新图标" : title;

        for (Item item : todo) {
            if (progress == 0 || progress % 20 == 0) {
                notifyProgress(app, workTitle, progress, total, success);
            }
            boolean ok = downloadItem(item, dir);
            if (ok) {
                success++;
                consecutiveFailed = 0;
                editor.putString(KEY_PREFIX_SHA + item.sourceId, item.sha256);
            } else {
                failed++;
                consecutiveFailed++;
            }
            progress++;
            if (progress % 20 == 0 || progress == total) {
                notifyProgress(app, workTitle, progress, total, success);
                editor.apply();
            }
            if (consecutiveFailed >= 8) {
                // 连续失败说明网络可能已断开，本轮先停，保留 pending 下次继续
                break;
            }
        }
        editor.apply();

        if (failed == 0 && progress == total) {
            editor.putString(KEY_INDEX_SHA, indexSha);
            clearPending(editor);
            editor.apply();
            String msg = (incremental ? "更新完成" : "下载完成")
                    + "：新增/更新 " + success + " 枚，已存在 " + already + " 枚，失败 0 枚";
            notifyDone(app, msg, success, already, 0);
        } else {
            int remain = total - progress;
            String msg = (incremental ? "更新" : "下载")
                    + "中断：成功 " + success + " 枚，失败 " + failed
                    + " 枚，剩余 " + remain + " 枚，下次打开自动继续";
            notifyDone(app, msg, success, already, failed);
        }
    }

    private static void clearPending(SharedPreferences.Editor editor) {
        editor.putBoolean(KEY_PENDING, false).remove(KEY_PENDING_MODE);
    }

    private static boolean downloadItem(Item item, File dir) {
        File target = cacheFile(dir, item.sourceId);
        File part = partFile(target);
        String path = "drawable/" + item.file;
        try {
            long have = part.isFile() ? part.length() : 0L;
            if (item.bytes > 0 && have > item.bytes) {
                part.delete();
                have = 0L;
            }
            if (item.bytes > 0 && have == item.bytes) {
                if (item.sha256.equalsIgnoreCase(sha256File(part))) {
                    return commitPart(part, target);
                }
                part.delete();
                have = 0L;
            }
            // 首次尝试：从 .part 已有长度续传；校验/范围失败后清空重下一次
            for (int attempt = 0; attempt < 2; attempt++) {
                int result = fetchToPart(path, part);
                if (result == RESULT_OK) {
                    String actual = sha256File(part);
                    if (item.sha256.equalsIgnoreCase(actual)) {
                        return commitPart(part, target);
                    }
                    // 拼接内容校验失败：删除后从头再下一次
                    part.delete();
                    continue;
                }
                if (result == RESULT_RANGE_INVALID) {
                    part.delete();
                    continue;
                }
                // 网络异常：保留 .part，下次断点续传
                return false;
            }
            if (part.isFile()) {
                part.delete();
            }
            return false;
        } catch (Throwable t) {
            Log.w(TAG, "download failed " + item.sourceId, t);
            return false;
        }
    }

    /**
     * 下载到 .part 文件。若 .part 已有数据则带 Range 头续传；服务端不支持 Range 时自动覆盖重下。
     */
    private static int fetchToPart(String path, File part) {
        for (String base : BASES) {
            HttpURLConnection conn = null;
            InputStream in = null;
            boolean wrote = false;
            try {
                long have = part.isFile() ? part.length() : 0L;
                URL url = new URL(base + path);
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(30000);
                conn.setRequestMethod("GET");
                conn.setInstanceFollowRedirects(true);
                conn.setRequestProperty("Accept-Encoding", "identity");
                conn.setRequestProperty("User-Agent", "SmartisanIconHub");
                if (have > 0) {
                    conn.setRequestProperty("Range", "bytes=" + have + "-");
                }
                int code = conn.getResponseCode();
                if (code == 416 && have > 0) {
                    return RESULT_RANGE_INVALID;
                }
                if (code != HttpURLConnection.HTTP_OK && code != 206) {
                    continue;
                }
                boolean append = (code == 206 && have > 0);
                File parent = part.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }
                in = conn.getInputStream();
                FileOutputStream out = new FileOutputStream(part, append);
                try {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        wrote = true;
                    }
                    out.flush();
                } finally {
                    try {
                        out.close();
                    } catch (Throwable ignored) {
                    }
                }
                return RESULT_OK;
            } catch (Throwable t) {
                Log.w(TAG, "fetch fail " + path + " : " + t);
                if (wrote) {
                    // 已写入部分数据，保留 .part 供下次续传
                    return RESULT_FAIL;
                }
            } finally {
                if (in != null) {
                    try {
                        in.close();
                    } catch (Throwable ignored) {
                    }
                }
                if (conn != null) {
                    try {
                        conn.disconnect();
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        return RESULT_FAIL;
    }

    private static boolean commitPart(File part, File target) {
        try {
            if (target.exists()) {
                target.delete();
            }
            if (part.renameTo(target)) {
                return true;
            }
            FileInputStream in = new FileInputStream(part);
            FileOutputStream out = new FileOutputStream(target, false);
            try {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
                out.flush();
            } finally {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
                try {
                    out.close();
                } catch (Throwable ignored) {
                }
            }
            if (part.exists()) {
                part.delete();
            }
            return target.isFile() && target.length() > 0;
        } catch (Throwable t) {
            Log.w(TAG, "commit failed " + target, t);
            return false;
        }
    }

    private static File partFile(File target) {
        return new File(target.getPath() + ".part");
    }

    private static File cacheFile(File dir, String sourceId) {
        return new File(dir, sanitize(sourceId + "@0@original") + ".img");
    }

    private static String sanitize(String value) {
        return value.replaceAll("[^A-Za-z0-9._~@-]", "_");
    }

    private static List<Item> parseIndex(String text) throws Exception {
        JSONObject root = new JSONObject(text);
        JSONArray arr = root.getJSONArray("icons");
        List<Item> list = new ArrayList<Item>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            String pkg = o.optString("package", "");
            String file = o.optString("file", "");
            String sha = o.optString("sha256", "");
            int bytes = o.optInt("bytes", 0);
            if (pkg.length() > 0 && file.length() > 0 && sha.length() > 0) {
                list.add(new Item(pkg, file, sha, bytes));
            }
        }
        return list;
    }

    private static byte[] fetchBytes(String path) {
        for (String base : BASES) {
            HttpURLConnection conn = null;
            InputStream in = null;
            try {
                URL url = new URL(base + path);
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(30000);
                conn.setRequestMethod("GET");
                conn.setInstanceFollowRedirects(true);
                conn.setRequestProperty("Accept-Encoding", "identity");
                conn.setRequestProperty("User-Agent", "SmartisanIconHub");
                int code = conn.getResponseCode();
                if (code != HttpURLConnection.HTTP_OK) {
                    continue;
                }
                in = conn.getInputStream();
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                }
                byte[] result = bos.toByteArray();
                if (result.length > 0) {
                    return result;
                }
            } catch (Throwable t) {
                Log.w(TAG, "fetch fail " + path + " : " + t);
            } finally {
                if (in != null) {
                    try {
                        in.close();
                    } catch (Throwable ignored) {
                    }
                }
                if (conn != null) {
                    try {
                        conn.disconnect();
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        return null;
    }

    private static String sha256(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(data);
            return hex(md.digest());
        } catch (Throwable t) {
            return "";
        }
    }

    private static String sha256File(File file) {
        FileInputStream in = null;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            in = new FileInputStream(file);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                md.update(buf, 0, n);
            }
            return hex(md.digest());
        } catch (Throwable t) {
            return "";
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            int v = b & 0xff;
            sb.append(Character.forDigit(v >>> 4, 16));
            sb.append(Character.forDigit(v & 0xf, 16));
        }
        return sb.toString();
    }

    private static void initChannel(Context context) {
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null || Build.VERSION.SDK_INT < 26) {
                return;
            }
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL, "图标本地缓存", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("下载云端图标与增量更新进度");
            nm.createNotificationChannel(channel);
        } catch (Throwable ignored) {
        }
    }

    private static Notification build(Context context, String title, String text, int progress, int total, boolean indeterminate) {
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            builder = new Notification.Builder(context, CHANNEL);
        } else {
            builder = new Notification.Builder(context);
        }
        builder.setContentTitle(title);
        builder.setContentText(text);
        builder.setSmallIcon(android.R.drawable.stat_sys_download);
        builder.setOngoing(false);
        builder.setAutoCancel(true);
        if (total > 0) {
            builder.setProgress(total, progress, indeterminate);
        }
        return builder.build();
    }

    private static void notifyProgress(Context context, String title, int progress, int total, int success) {
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) {
                return;
            }
            String text = progress + " / " + total + "（成功 " + success + "）";
            nm.notify(NOTIFY_ID, build(context, title, text, progress, total, false));
        } catch (Throwable ignored) {
        }
    }

    private static void notifyDone(Context context, String message, int added, int existed, int failed) {
        try {
            final Context app = context.getApplicationContext();
            final String msg = message;
            new Handler(Looper.getMainLooper()).post(new Runnable() {
                @Override
                public void run() {
                    try {
                        Toast.makeText(app, msg, Toast.LENGTH_SHORT).show();
                    } catch (Throwable ignored) {
                    }
                }
            });
        } catch (Throwable ignored) {
        }
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.notify(NOTIFY_ID, build(context, "图标本地缓存", message, 0, 0, false));
            }
        } catch (Throwable ignored) {
        }
        Log.i("IconCache", message);
    }

    static final class Item {
        final String sourceId;
        final String file;
        final String sha256;
        final int bytes;

        Item(String sourceId, String file, String sha256, int bytes) {
            this.sourceId = sourceId;
            this.file = file;
            this.sha256 = sha256;
            this.bytes = bytes;
        }
    }
}
