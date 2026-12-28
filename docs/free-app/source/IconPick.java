package o;

import android.app.Activity;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.widget.Toast;

import com.smartisan.iconhub.IconHubApp;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 图标选择/自定义图标/导出设置 辅助逻辑。 */
public final class IconPick {
    public static final String CUSTOM_PREFS = "iconhub_custom_picks_v1";
    public static final String EXPORT_PREFS = "iconhub_export_settings";
    public static final String KEY_KEEP_RAW = "keep_unadapted_raw";

    public static volatile ON ON_INSTANCE;
    private static volatile String curPkg;
    private static volatile String curAct;
    private static volatile String curLabel;
    private static volatile long lastGalleryRetry = 0L;

    private IconPick() {}

    // ---------- 全局与基础 ----------

    public static void registerOn(ON on) {
        ON_INSTANCE = on;
    }

    public static Context ctx() {
        try {
            IconHubApp app = IconHubApp.y;
            if (app != null) return app;
        } catch (Throwable t) { }
        return null;
    }

    public static String labelOf(String pkg) {
        if (pkg == null || pkg.length() == 0) return null;
        try {
            Context c = ctx();
            if (c == null) return null;
            CharSequence cs = c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(pkg, 0));
            if (cs != null && cs.length() > 0) return cs.toString();
        } catch (Throwable t) { }
        return null;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().length() == 0;
    }

    private static boolean isOriginal(String s) {
        return "__original__".equals(s);
    }

    private static void toast(String msg) {
        if (msg == null) return;
        try {
            Context c = ctx();
            if (c != null) Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
        } catch (Throwable t) { }
    }

    // ---------- 自定义图标记忆 ----------

    private static String key(String pkg, String act) {
        return "c:" + (pkg == null ? "" : pkg) + "#" + (act == null ? "" : act);
    }

    /** 记录用户选择的自定义图标（仅记录非"原图标"来源；选原图标/恢复默认不覆盖已有记录）。 */
    public static void remember(String pkg, String sourceId, String act) {
        if (isBlank(pkg) || isBlank(sourceId) || isOriginal(sourceId)) return;
        try {
            Context c = ctx();
            if (c == null) return;
            SharedPreferences sp = c.getSharedPreferences(CUSTOM_PREFS, 0);
            sp.edit().putString(key(pkg, act), sourceId).apply();
        } catch (Throwable t) { }
    }

    public static String remembered(String pkg, String act) {
        try {
            Context c = ctx();
            if (c == null) return null;
            SharedPreferences sp = c.getSharedPreferences(CUSTOM_PREFS, 0);
            String v = sp.getString(key(pkg, act), null);
            if (!isBlank(v)) return v;
            // 兼容 activity 为空/不一致的情况：按包名再找一次
            for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
                String k = e.getKey();
                if (k != null && k.startsWith("c:" + pkg + "#") && e.getValue() instanceof String) {
                    String val = (String) e.getValue();
                    if (!isBlank(val)) return val;
                }
            }
        } catch (Throwable t) { }
        return null;
    }

    /** 扫描安装应用时恢复上次记住的自定义图标；若当前选择原图标，仍把自定义图标作为可切换的替代图标显示。 */
    public static WM withRemembered(WM wm) {
        if (wm == null) return null;
        try {
            String custom = wm.l;
            if (isBlank(custom)) custom = remembered(wm.a, wm.b);
            if (isBlank(custom)) return wm;
            String e = wm.e;
            if (wm.m) e = custom;
            if (custom.equals(wm.l) && (e == null ? wm.e == null : e.equals(wm.e))) return wm;
            return new WM(wm.a, wm.b, wm.c, wm.d, e, wm.f, wm.g, wm.h, wm.i, wm.j, wm.k, custom, wm.m);
        } catch (Throwable t) {
            return wm;
        }
    }

    // ---------- 应用页样式列表 ----------

    public static void setCurrentApp(String pkg, String act) {
        curPkg = pkg;
        curAct = act;
    }

    /** 构建“可选图标样式”列表：保留原顺序，把记住的自定义图标补到最前面（去重）。 */
    public static List buildStyles(List list, IconHubApp app, WM wm, String pkg) {
        ArrayList out = new ArrayList();
        Set<String> seen = new HashSet<String>();
        if (wm != null) {
            String p = isBlank(wm.a) ? pkg : wm.a;
            setCurrentApp(p, wm.b);
        } else {
            setCurrentApp(pkg, null);
        }
        if (list != null) {
            for (Object o : list) {
                if (o instanceof wj) {
                    wj w = (wj) o;
                    if (w.a != null && seen.add(w.a)) out.add(w);
                }
            }
        }
        // 图标包导入的未适配图标：全部列入可选图标样式供用户选择
        try {
            String p = (wm != null && !isBlank(wm.a)) ? wm.a : pkg;
            if (!isBlank(p) && app != null && app.c() != null) {
                uj cat = app.c().k;
                if (cat != null) {
                    List<String> ex = PackExt.extras(p);
                    if (ex != null) {
                        for (String s : ex) {
                            if (isBlank(s)) continue;
                            wj w = null;
                            try { w = cat.d(s); } catch (Throwable t) { }
                            if (w != null && w.a != null && seen.add(w.a)) out.add(w);
                        }
                    }
                }
            }
        } catch (Throwable t) { }
        try {
            if (wm != null && app != null && app.c() != null) {
                uj cat = app.c().k;
                if (cat != null) {
                    String custom = wm.l;
                    if (isBlank(custom)) custom = remembered(wm.a, wm.b);
                    if (!isBlank(custom)) {
                        wj cw = null;
                        try { cw = cat.d(custom); } catch (Throwable t) { }
                        if (cw != null && cw.a != null && seen.add(cw.a)) {
                            out.add(0, cw);
                        }
                    }
                }
            }
        } catch (Throwable t) { }
        return out;
    }

    /** 供 Jc 调用：从 Jc 持有字段取参数（避免 smali 高寄存器访问字段限制）。 */
    public static List buildStylesJc(List list, Jc jc) {
        if (jc == null) return list;
        WM wm = null;
        try {
            Object v = jc.n != null ? jc.n.getValue() : null;
            if (v instanceof WM) wm = (WM) v;
        } catch (Throwable t) { }
        return buildStyles(list != null ? list : jc.j, jc.r, wm, jc.k);
    }

    // ---------- 点击选择 ----------

    public static void selectStyle(wj w) {
        if (w == null) return;
        ON on = ON_INSTANCE;
        String pkg = curPkg;
        String act = curAct;
        if (on == null || isBlank(pkg)) return;
        try {
            on.p(pkg, w.a, act);
            remember(pkg, w.a, act);
            String nm = isBlank(w.b) ? w.a : w.b;
            toast("已选用「" + nm + "」");
        } catch (Throwable t) { }
    }

    public static void selectRow(WM wm, int kind) {
        if (wm == null) return;
        ON on = ON_INSTANCE;
        if (on == null) return;
        try {
            if (kind == 0) {
                on.p(wm.a, "__original__", wm.b);
                toast("已使用「" + (isBlank(wm.c) ? wm.a : wm.c) + "」原图标（取消适配）");
            } else {
                String src = wm.e;
                if (isBlank(src)) src = wm.k;
                if (isBlank(src)) src = remembered(wm.a, wm.b);
                if (isBlank(src)) {
                    toast("该应用暂无可选图标样式");
                    return;
                }
                on.p(wm.a, src, wm.b);
                remember(wm.a, src, wm.b);
                toast("已使用适配后的图标（点击左侧原图可恢复）");
            }
        } catch (Throwable t) { }
    }

    public static boolean hasAltIcon(WM wm) {
        if (wm == null) return false;
        try {
            return wm.g() || wm.c() || !isBlank(wm.l) || !isBlank(remembered(wm.a, wm.b));
        } catch (Throwable t) {
            return false;
        }
    }

    // ---------- 图标库首页自动重试 ----------

    public static void autoRetryGallery(aF vm) {
        if (vm == null) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastGalleryRetry < 8000L) return;
        lastGalleryRetry = now;
        try {
            vm.f(true);
        } catch (Throwable t) { }
    }

    // ---------- 导出设置：未适配应用保留原图 ----------

    public static boolean keepUnadapted() {
        // 未适配应用保留原图标：强制开启，不再提供关闭开关
        return true;
    }

    public static String exportToggleLabel() {
        return "未适配应用保留原图标（不套背景/不裁切）：" + (keepUnadapted() ? "开启" : "关闭");
    }

    public static void toggleKeepUnadapted() {
        // 该功能已强制开启，不再提供切换入口
    }

    private static String sanitize(String s) {
        StringBuilder sb = new StringBuilder();
        if (s != null) {
            for (int i = 0; i < s.length() && sb.length() < 36; i++) {
                char ch = Character.toLowerCase(s.charAt(i));
                if ((ch >= 'a' && ch <= 'z') || (ch >= '0' && ch <= '9')) sb.append(ch);
                else sb.append('_');
            }
        }
        if (sb.length() == 0) sb.append("app");
        return sb.toString();
    }

    private static String makeDrawableName(String pkg, String act) {
        String base = "una_" + sanitize(pkg);
        return base + "_" + Integer.toHexString((pkg + "#" + (act == null ? "" : act)).hashCode() & 0x7fffffff);
    }

    private static boolean writePng(Bitmap bmp, File file) {
        FileOutputStream fos = null;
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory()) parent.mkdirs();
            fos = new FileOutputStream(file);
            return bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        } catch (Throwable t) {
            return false;
        } finally {
            try { if (fos != null) fos.close(); } catch (Throwable t) { }
        }
    }

    /**
     * 为没有适配图标（或明确选择原图标）的已安装应用追加原图映射，
     * 让第三方桌面（vivo/OriginOS 等）直接使用原图，不再自动套圆角矩形背景框或裁切。
     */
    public static void appendUnadapted(ArrayList out, YK yk, File tempDir) {
        if (out == null || yk == null || tempDir == null) return;
        if (!keepUnadapted()) return;
        try {
            IconHubApp app = yk.b;
            ON on = yk.c;
            if (app == null || on == null) return;
            Object stateObj = on.f.getValue();
            if (!(stateObj instanceof cN)) return;
            List apps = ((cN) stateObj).a;
            if (apps == null || apps.isEmpty()) return;

            Set<String> existingComps = new HashSet<String>();
            Set<String> existingPkgs = new HashSet<String>();
            Set<String> existingDrawables = new HashSet<String>();
            for (Object o : out) {
                if (o instanceof YJ) {
                    YJ y = (YJ) o;
                    if (y.a != null) {
                        existingComps.add(y.a);
                        int idx = y.a.indexOf('/');
                        existingPkgs.add(idx > 0 ? y.a.substring(0, idx) : y.a);
                    }
                    if (y.b != null) existingDrawables.add(y.b);
                }
            }

            android.content.pm.PackageManager pm = app.getPackageManager();
            // tempDir 传入的是目标 APK 的文件路径，原始图标必须放到其所在临时目录下的子目录，
            // 不能直接拿文件路径当目录（否则会把目标 APK 路径建成目录，导致保存失败）。
            File parent = tempDir.getParentFile();
            File rawDir = new File(parent != null ? parent : tempDir, "raw_unadapted");
            int added = 0;
            for (Object o : apps) {
                if (!(o instanceof WM)) continue;
                WM wm = (WM) o;
                if (wm == null || isBlank(wm.a)) continue;
                String pkg = wm.a;
                // 当前选中适配/自定义图标的应用，不必再补原图
                if (!wm.m && !isBlank(wm.e)) continue;
                if (existingPkgs.contains(pkg)) continue;

                String act = wm.b;
                if (isBlank(act)) {
                    try {
                        android.content.Intent li = pm.getLaunchIntentForPackage(pkg);
                        if (li != null && li.getComponent() != null) act = li.getComponent().getClassName();
                    } catch (Throwable t) { }
                }
                if (isBlank(act)) continue;
                String comp = act.indexOf('/') >= 0 ? act : (pkg + "/" + act);
                if (!existingComps.add(comp)) continue;
                existingPkgs.add(pkg);

                Drawable icon = null;
                try {
                    icon = pm.getActivityIcon(new ComponentName(pkg, act));
                } catch (Throwable t) { }
                if (icon == null) {
                    try { icon = pm.getApplicationIcon(pkg); } catch (Throwable t) { }
                }
                if (icon == null) continue;

                if (!comp.matches("[a-zA-Z0-9_.$]+/[a-zA-Z0-9_.$]+")) continue;
                String dname = makeDrawableName(pkg, act);
                if (!dname.matches("[a-z][a-z0-9_]*")) continue;
                if (!existingDrawables.add(dname)) continue;
                try {
                    int size = 192;
                    Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                    Canvas canvas = new Canvas(bmp);
                    icon.setBounds(0, 0, size, size);
                    icon.draw(canvas);
                    File f = new File(rawDir, dname + ".png");
                    if (writePng(bmp, f)) {
                        out.add(new YJ(f, comp, dname));
                        added++;
                    }
                    try { bmp.recycle(); } catch (Throwable t) { }
                } catch (Throwable t) { }
            }
        } catch (Throwable t) { }
    }

    // ---------- 通知权限与主线程提示 ----------

    public static void requestNotifPermission(final Activity a) {
        if (a == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                if (a.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                    SharedPreferences sp = a.getSharedPreferences("iconhub_ui_prefs", 0);
                    if (sp.getBoolean("notif_perm_asked", false)) return;
                    sp.edit().putBoolean("notif_perm_asked", true).apply();
                    a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1001);
                }
            }
        } catch (Throwable t) { }
    }

    public static void toastOnMain(final Context c, final String msg) {
        if (c == null || msg == null || msg.trim().length() == 0) return;
        try {
            final Context app = c.getApplicationContext();
            new Handler(Looper.getMainLooper()).post(new Runnable() {
                @Override public void run() {
                    try { Toast.makeText(app != null ? app : c, msg, Toast.LENGTH_LONG).show(); } catch (Throwable t) { }
                }
            });
        } catch (Throwable t) { }
    }

    // ---------- 打包并保存 APK / 导出诊断日志 ----------

    private static volatile boolean pendingSave = false;

    private static void copyStream(InputStream in, OutputStream out) throws Exception {
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        out.flush();
    }

    private static void closeQuietly(java.io.Closeable c) {
        try { if (c != null) c.close(); } catch (Throwable t) { }
    }

    private static boolean saveApkLegacy(Context ctx, File src, String name) {
        FileOutputStream fos = null;
        FileInputStream fin = null;
        try {
            File dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir == null) dir = ctx.getFilesDir();
            if (dir != null && !dir.isDirectory()) dir.mkdirs();
            File out = new File(dir, name);
            fin = new FileInputStream(src);
            fos = new FileOutputStream(out);
            copyStream(fin, fos);
            toastOnMain(ctx, "图标包已保存到：" + out.getAbsolutePath());
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            closeQuietly(fin);
            closeQuietly(fos);
        }
    }

    public static boolean saveApk(Context ctx, File src) {
        if (ctx == null || src == null || !src.isFile() || src.length() <= 0) return false;
        String name = src.getName();
        if (name == null || name.length() == 0) name = "SmartisanIconPack.apk";
        if (!name.toLowerCase(Locale.ROOT).endsWith(".apk")) name = name + ".apk";
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, "application/vnd.android.package-archive");
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SmartisanIconPack");
                cv.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri uri = ctx.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) return saveApkLegacy(ctx, src, name);
                InputStream in = null;
                OutputStream os = null;
                try {
                    in = new FileInputStream(src);
                    os = ctx.getContentResolver().openOutputStream(uri);
                    if (os == null) throw new java.io.IOException("openOutputStream null");
                    copyStream(in, os);
                } finally {
                    closeQuietly(in);
                    closeQuietly(os);
                }
                ContentValues done = new ContentValues();
                done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                ctx.getContentResolver().update(uri, done, null, null);
                toastOnMain(ctx, "图标包已保存到 下载/SmartisanIconPack/" + name);
                return true;
            }
            return saveApkLegacy(ctx, src, name);
        } catch (Throwable t) {
            return saveApkLegacy(ctx, src, name);
        }
    }

    /** 「打包图标包并保存」：已有生成结果则直接保存；否则先生成（不安装），完成后自动保存。 */
    public static void saveOrGenerate(YK yk, Dz latest) {
        if (yk == null) return;
        try {
            Object st = null;
            try { st = yk.f != null ? yk.f.getValue() : null; } catch (Throwable t) { }
            if (st instanceof HK) {
                HK hk = (HK) st;
                if (!isBlank(hk.c)) {
                    toastOnMain(ctx(), "正在生成图标包，请稍候");
                    return;
                }
            }
            if (latest != null && latest.a != null && latest.a.isFile() && latest.a.length() > 0) {
                pendingSave = false;
                final Context c = ctx();
                final File f = latest.a;
                new Thread(new Runnable() {
                    @Override public void run() {
                        if (!saveApk(c, f)) toastOnMain(c, "保存失败，请检查存储空间");
                    }
                }).start();
                return;
            }
            pendingSave = true;
            toastOnMain(ctx(), "开始生成图标包，完成后自动保存到下载目录");
            yk.i(false);
        } catch (Throwable t) {
            pendingSave = false;
            toastOnMain(ctx(), "打包失败：" + t.getMessage());
        }
    }

    public static void onGenerated(YK yk, Dz dz, boolean install) {
        if (install || !pendingSave) return;
        pendingSave = false;
        if (dz == null || dz.a == null || !dz.a.isFile()) {
            toastOnMain(ctx(), "图标包已生成，但未找到输出文件");
            return;
        }
        final Context c = ctx();
        final File f = dz.a;
        new Thread(new Runnable() {
            @Override public void run() {
                if (!saveApk(c, f)) toastOnMain(c, "保存失败，请检查存储空间");
            }
        }).start();
    }

    public static void clearPendingSave() {
        pendingSave = false;
    }

    private static String saveTextFile(Context ctx, String name, byte[] data, String mime) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SmartisanIconHub");
                cv.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri uri = ctx.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) return null;
                OutputStream os = null;
                try {
                    os = ctx.getContentResolver().openOutputStream(uri);
                    if (os == null) return null;
                    os.write(data);
                    os.flush();
                } finally {
                    closeQuietly(os);
                }
                ContentValues done = new ContentValues();
                done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                ctx.getContentResolver().update(uri, done, null, null);
                return "下载/SmartisanIconHub/" + name;
            }
            File dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir == null) dir = ctx.getFilesDir();
            if (dir != null && !dir.isDirectory()) dir.mkdirs();
            File out = new File(dir, name);
            FileOutputStream fos = new FileOutputStream(out);
            try { fos.write(data); fos.flush(); } finally { closeQuietly(fos); }
            return out.getAbsolutePath();
        } catch (Throwable t) {
            return null;
        }
    }

    /** 导出诊断日志到下载目录并提示结果。 */
    public static void exportDiag(Context c) {
        if (c == null) c = ctx();
        if (c == null) return;
        try {
            String log = "";
            try {
                Object v = Class.forName("o.Diag").getMethod("readLog").invoke(null);
                if (v instanceof String) log = (String) v;
            } catch (Throwable t) { log = "(读取日志失败: " + t + ")"; }
            String logPath = "";
            try {
                Object v = Class.forName("o.Diag").getMethod("logPath").invoke(null);
                if (v != null) logPath = String.valueOf(v);
            } catch (Throwable t) { }
            String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
            StringBuilder sb = new StringBuilder();
            sb.append("IconHub 诊断日志 ").append(ts).append("\n");
            sb.append("记录文件: ").append(logPath).append("\n\n");
            sb.append(log).append("\n");
            String name = "iconhub-diag-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".txt";
            byte[] data = sb.toString().getBytes(StandardCharsets.UTF_8);
            String where = saveTextFile(c, name, data, "text/plain");
            if (where != null) toastOnMain(c, "诊断日志已导出到 " + where);
            else toastOnMain(c, "导出诊断日志失败");
        } catch (Throwable t) {
            toastOnMain(c, "导出诊断日志失败：" + t.getMessage());
        }
    }

    public static void refreshApps() {
        try {
            ON on = ON_INSTANCE;
            if (on != null) on.l();
        } catch (Throwable t) { }
    }

    // ---------- 图库匹配结果：列表 + 详情 ----------

    private static volatile WM matchWm;
    private static volatile String matchLabel;
    private static volatile List<wj> matchItems = Collections.emptyList();
    private static volatile wj matchFirst;
    private static volatile String matchCurrent;
    private static volatile String matchClickId;
    private static volatile boolean matchUsingOriginal;

    public static void setMatchContext(WM wm, String label, NZ nz, wj matched) {
        if (wm == null) return;
        String pkg = wm.a;
        String appName = !isBlank(label) ? label : wm.c;
        ArrayList<wj> out = new ArrayList<wj>();
        try {
            Object v = nz != null ? nz.getValue() : null;
            if (v instanceof List) {
                for (Object o : (List) v) {
                    if (o instanceof wj) {
                        wj w = (wj) o;
                        if (w.a != null
                                && sameAppIcon(w, pkg, appName)
                                && !containsW(out, w.a)) {
                            out.add(w);
                        }
                    }
                }
            }
            if (out.isEmpty() && matched != null && matched.a != null) out.add(matched);
        } catch (Throwable t) { }
        matchWm = wm;
        matchLabel = !isBlank(label) ? label : (isBlank(wm.c) ? wm.a : wm.c);
        matchItems = out;
        matchFirst = out.isEmpty() ? matched : out.get(0);
        matchClickId = matched != null ? matched.a : (matchFirst != null ? matchFirst.a : null);
        matchUsingOriginal = wm.m;
        String cur = null;
        if (!wm.m) {
            cur = wm.l;
            if (isBlank(cur)) cur = wm.e;
            if (isBlank(cur)) cur = wm.k;
        }
        matchCurrent = cur;
        saveMatchContext();
        RunLog.log("Match", "设置匹配上下文 app=" + wm.a + " label=" + matchLabel + " candidates=" + out.size()
                + " current=" + matchCurrent + " original=" + matchUsingOriginal);
    }

    // ---------- 匹配上下文持久化（避免页面重建后列表被清空） ----------

    private static final String MATCH_PREFS = "iconhub_match_ctx_v1";
    private static final String KEY_MATCH = "ctx";

    private static JSONObject wjToJson(wj w) throws Exception {
        JSONObject o = new JSONObject();
        o.put("a", js(w.a));
        o.put("b", js(w.b));
        o.put("c", js(w.c));
        if (w.d instanceof List) {
            JSONArray arr = new JSONArray();
            for (Object x : (List) w.d) arr.put(String.valueOf(x));
            o.put("d", arr);
        }
        o.put("e", js(w.e));
        o.put("f", js(w.f));
        o.put("g", js(w.g));
        o.put("h", js(w.h));
        o.put("i", js(w.i));
        o.put("j", w.j);
        if (w.k != null) o.put("k", w.k.booleanValue());
        o.put("l", js(w.l));
        return o;
    }

    private static wj wjFromJson(JSONObject o) {
        try {
            ArrayList<String> pkgs = new ArrayList<String>();
            JSONArray da = o.optJSONArray("d");
            if (da != null) {
                for (int i = 0; i < da.length(); i++) pkgs.add(da.optString(i, ""));
            }
            Boolean kb = null;
            if (o.has("k") && !o.isNull("k")) kb = Boolean.valueOf(o.optBoolean("k", false));
            return new wj(
                    o.optString("a", ""),
                    o.optString("b", ""),
                    o.optString("c", ""),
                    pkgs,
                    o.optString("e", ""),
                    o.optString("f", ""),
                    o.optString("g", ""),
                    o.optString("h", ""),
                    o.optString("i", ""),
                    o.optBoolean("j", false),
                    kb,
                    o.optString("l", ""));
        } catch (Throwable t) {
            return null;
        }
    }

    private static void saveMatchContext() {
        try {
            Context c = ctx();
            if (c == null || matchWm == null) return;
            JSONObject root = new JSONObject();
            JSONObject app = new JSONObject();
            WM wm = matchWm;
            app.put("pkg", js(wm.a));
            app.put("act", js(wm.b));
            app.put("name", js(wm.c));
            app.put("cur", js(matchCurrent));
            app.put("orig", matchUsingOriginal);
            root.put("app", app);
            root.put("label", js(matchLabel));
            root.put("clickId", js(matchClickId));
            JSONArray arr = new JSONArray();
            List<wj> items = matchItems;
            if (items != null) {
                for (wj w : items) {
                    if (w != null) arr.put(wjToJson(w));
                }
            }
            root.put("items", arr);
            c.getSharedPreferences(MATCH_PREFS, 0).edit().putString(KEY_MATCH, root.toString()).apply();
        } catch (Throwable t) {
            RunLog.logThrowable("MatchCtx", t);
        }
    }

    public static synchronized boolean restoreMatchContext() {
        if (matchWm != null && matchItems != null && !matchItems.isEmpty()) return true;
        try {
            Context c = ctx();
            if (c == null) return false;
            String s = c.getSharedPreferences(MATCH_PREFS, 0).getString(KEY_MATCH, null);
            if (isBlank(s)) return false;
            JSONObject root = new JSONObject(s);
            JSONObject app = root.optJSONObject("app");
            String pkg = app != null ? app.optString("pkg", "") : "";
            if (isBlank(pkg)) return false;
            if (matchWm == null) {
                String act = app.optString("act", "");
                String name = app.optString("name", "");
                String cur = app.optString("cur", "");
                boolean orig = app.optBoolean("orig", false);
                matchWm = new WM(pkg, act, name, null, cur, "", "", new ArrayList<String>(), false, "", "", "", orig);
                matchLabel = root.optString("label", "");
                if (isBlank(matchLabel)) matchLabel = isBlank(name) ? pkg : name;
                matchCurrent = isBlank(cur) ? null : cur;
                matchUsingOriginal = orig;
                matchClickId = root.optString("clickId", "");
            }
            if (matchItems == null || matchItems.isEmpty()) {
                JSONArray arr = root.optJSONArray("items");
                ArrayList<wj> items = new ArrayList<wj>();
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        wj w = wjFromJson(o);
                        if (w != null && w.a != null && !containsW(items, w.a)) items.add(w);
                    }
                }
                if (!items.isEmpty()) matchItems = items;
            }
            matchFirst = matchItems.isEmpty() ? null : matchItems.get(0);
            RunLog.log("MatchCtx", "从本地恢复匹配上下文 app=" + pkg + " candidates=" + matchItems.size());
            return matchWm != null && !matchItems.isEmpty();
        } catch (Throwable t) {
            RunLog.logThrowable("MatchCtx", t);
            return false;
        }
    }

    private static void persistMatchState() {
        saveMatchContext();
    }

    private static String js(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    /** 仅保留与当前应用同包名或同应用名的图标，过滤掉仅名称模糊关联的候选。 */
    private static boolean sameAppIcon(wj w, String pkg, String appName) {
        if (w == null) return false;
        try {
            if (!isBlank(pkg) && w.d instanceof List) {
                for (Object o : (List) w.d) {
                    if (o != null && pkg.equalsIgnoreCase(String.valueOf(o))) return true;
                }
            }
        } catch (Throwable t) { }
        try {
            if (!isBlank(appName) && !isBlank(w.b)) {
                return appName.trim().equalsIgnoreCase(w.b.trim());
            }
        } catch (Throwable t) { }
        return false;
    }

    private static boolean containsW(List<wj> list, String id) {
        for (wj w : list) if (w != null && w.a != null && w.a.equals(id)) return true;
        return false;
    }

    public static List<wj> matchList() {
        if (matchItems == null || matchItems.isEmpty()) restoreMatchContext();
        return new ArrayList<wj>(matchItems);
    }

    public static wj matchFirst() {
        if (matchFirst == null && (matchItems == null || matchItems.isEmpty())) restoreMatchContext();
        return matchFirst;
    }

    public static WM matchApp() {
        if (matchWm == null) restoreMatchContext();
        return matchWm;
    }

    public static String matchLabelText() {
        if (isBlank(matchLabel)) restoreMatchContext();
        return matchLabel;
    }

    public static boolean isMatchCurrent(wj w) {
        if (w == null || matchUsingOriginal) return false;
        return w.a != null && w.a.equals(matchCurrent);
    }

    public static boolean isMatchOriginal() {
        return matchUsingOriginal;
    }

    public static boolean openMatchList(wj clicked) {
        if (matchItems == null || matchItems.isEmpty()) restoreMatchContext();
        if (matchItems == null || matchItems.isEmpty()) return false;
        if (clicked == null || clicked.a == null || !clicked.a.equals(matchClickId)) return false;
        try {
            Context c = ctx();
            if (c == null) return false;
            Intent i = new Intent(c, IconPickGalleryActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean applyMatchIcon(wj w) {
        if (w == null || isBlank(w.a)) return false;
        try {
            ON on = ON_INSTANCE;
            WM wm = matchWm;
            String pkg = wm != null ? wm.a : null;
            String act = wm != null ? wm.b : null;
            if (on == null || isBlank(pkg)) return false;
            on.p(pkg, w.a, act);
            remember(pkg, w.a, act);
            matchCurrent = w.a;
            matchUsingOriginal = false;
            persistMatchState();
            String nm = isBlank(w.b) ? w.a : w.b;
            RunLog.log("Match", "选用图标 app=" + pkg + " icon=" + w.a + " name=" + nm);
            toast("已为「" + matchLabel + "」选用「" + nm + "」");
            refreshApps();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean restoreOriginalIcon(boolean cancelAdapt) {
        try {
            ON on = ON_INSTANCE;
            WM wm = matchWm;
            String pkg = wm != null ? wm.a : null;
            String act = wm != null ? wm.b : null;
            if (on == null || isBlank(pkg)) return false;
            on.p(pkg, "__original__", act);
            if (cancelAdapt) forget(pkg, act);
            matchCurrent = null;
            matchUsingOriginal = true;
            persistMatchState();
            RunLog.log("Match", "恢复原图标 app=" + pkg + " cancelAdapt=" + cancelAdapt);
            toast(cancelAdapt
                    ? "已取消适配，「" + matchLabel + "」恢复原图标"
                    : "已恢复「" + matchLabel + "」原图标");
            refreshApps();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void forget(String pkg, String act) {
        try {
            Context c = ctx();
            if (c == null || pkg == null) return;
            SharedPreferences sp = c.getSharedPreferences(CUSTOM_PREFS, 0);
            SharedPreferences.Editor ed = sp.edit();
            ed.remove(key(pkg, act));
            for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
                String k = e.getKey();
                if (k != null && k.startsWith("c:" + pkg + "#")) ed.remove(k);
            }
            ed.apply();
        } catch (Throwable t) { }
    }

    // ---------- Compose 点击回调 ----------

    public static final class Row implements bD {
        private final WM wm;
        private final int kind;
        public Row(WM wm, int kind) { this.wm = wm; this.kind = kind; }
        @Override public Object b() {
            selectRow(wm, kind);
            return gu0.a;
        }
    }

    public static final class Style implements bD {
        private final wj w;
        public Style(wj w) { this.w = w; }
        @Override public Object b() {
            selectStyle(w);
            return gu0.a;
        }
    }

    public static final class Toggle implements bD {
        @Override public Object b() {
            toggleKeepUnadapted();
            return gu0.a;
        }
    }

    public static final class SaveOnly implements bD {
        private final YK yk;
        private final Dz latest;
        public SaveOnly(YK yk, Dz latest) { this.yk = yk; this.latest = latest; }
        @Override public Object b() {
            saveOrGenerate(yk, latest);
            return gu0.a;
        }
    }

    /** 我的页面 → 日志记录 入口。 */
    public static final class LogRow implements bD {
        @Override public Object b() {
            openLogSettings(ctx());
            return gu0.a;
        }
    }

    public static void openLogSettings(Context c) {
        if (c == null) c = ctx();
        if (c == null) return;
        try {
            Intent i = new Intent(c, LogActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable t) {
            RunLog.logThrowable("LogPage", t);
        }
    }
}
