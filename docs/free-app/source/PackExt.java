package o;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 多图标包适配：列出已安装图标包，合并 appfilter，保留多套图标供选择（不覆盖旧图标）。 */
public class PackExt {
    private static final String PREFS = "iconhub_pack_overlay_v2";
    private static final String KEY = "data";
    private static final String TAG = "PackExt";
    private static final String[] KNOWN_PACKS = {
            "com.smartisan.iconhub.generated",
            "com.anddoes.launcher", "com.novalauncher", "com.anddoes.launcher.nova",
            "org.adw.launcher", "com.majeur.launcher", "com.ts.launcher"
    };
    private static final String[] THEME_ACTIONS = {
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme"
    };

    private static Map<String, List<String>> sCache;

    // ---------- Context ----------

    public static Context appCtx() {
        try {
            Class<?> c = Class.forName("com.smartisan.iconhub.IconHubApp");
            Field f = c.getField("y");
            Object o = f.get(null);
            if (o instanceof Context) return (Context) o;
        } catch (Throwable t) { }
        try {
            Class<?> c = Class.forName("o.PackScan");
            Field f = c.getDeclaredField("sContext");
            f.setAccessible(true);
            Object o = f.get(null);
            if (o instanceof Context) return (Context) o;
        } catch (Throwable t) { }
        return null;
    }

    // ---------- 候选图标包 ----------

    private static boolean isKnown(String pkg) {
        if (pkg == null) return false;
        for (String k : KNOWN_PACKS) if (k.equals(pkg)) return true;
        return false;
    }

    public static ArrayList<String> listPacks(Context ctx) {
        ArrayList<String> out = new ArrayList<String>();
        if (ctx == null) return out;
        try {
            PackageManager pm = ctx.getPackageManager();
            String self = ctx.getPackageName();
            Intent q = new Intent();
            for (String act : THEME_ACTIONS) {
                q.setAction(act);
                try {
                    List<ResolveInfo> rs = pm.queryIntentActivities(q, 0);
                    if (rs != null) {
                        for (ResolveInfo ri : rs) {
                            if (ri == null || ri.activityInfo == null) continue;
                            String p = ri.activityInfo.packageName;
                            if (p == null || p.equals(self)) continue;
                            if (!out.contains(p)) out.add(p);
                        }
                    }
                } catch (Throwable t) { }
            }
            List<ApplicationInfo> all = pm.getInstalledApplications(0);
            if (all != null) {
                for (ApplicationInfo ai : all) {
                    if (ai == null || ai.packageName == null) continue;
                    String p = ai.packageName;
                    if (p.equals(self)) continue;
                    if (p.startsWith("com.smartisan.iconhub.generated") || isKnown(p)) {
                        if (!out.contains(p)) out.add(p);
                    }
                }
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, "listPacks failed", t);
        }
        return out;
    }

    public static String labelOf(Context ctx, String pkg) {
        try {
            PackageManager pm = ctx.getPackageManager();
            CharSequence cs = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
            if (cs != null && cs.length() > 0) return cs.toString();
        } catch (Throwable t) { }
        return pkg;
    }

    // ---------- 覆盖表读写（v2，pkg \t icon1 \t icon2 ...） ----------

    private static Map<String, List<String>> load(Context ctx) {
        if (sCache != null) return sCache;
        Map<String, List<String>> m = new LinkedHashMap<String, List<String>>();
        try {
            if (ctx != null) {
                SharedPreferences sp = ctx.getSharedPreferences(PREFS, 0);
                String data = sp.getString(KEY, "");
                if (data != null && data.length() > 0) {
                    String[] lines = data.split("\n");
                    for (String line : lines) {
                        if (line == null) continue;
                        line = line.trim();
                        if (line.length() == 0) continue;
                        String[] f = line.split("\t");
                        if (f.length < 2) continue;
                        String pkg = f[0].trim();
                        if (pkg.length() == 0) continue;
                        List<String> icons = m.get(pkg);
                        if (icons == null) { icons = new ArrayList<String>(); m.put(pkg, icons); }
                        for (int i = 1; i < f.length; i++) {
                            String ic = f[i].trim();
                            if (ic.length() > 0 && !icons.contains(ic)) icons.add(ic);
                        }
                    }
                }
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, "load overlay failed", t);
        }
        sCache = m;
        return m;
    }

    private static void save(Context ctx, Map<String, List<String>> m) {
        sCache = m;
        try {
            if (ctx == null) return;
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, List<String>> e : m.entrySet()) {
                List<String> v = e.getValue();
                if (v == null || v.isEmpty()) continue;
                if (sb.length() > 0) sb.append('\n');
                sb.append(e.getKey());
                for (String icon : v) { sb.append('\t'); sb.append(icon); }
            }
            SharedPreferences sp = ctx.getSharedPreferences(PREFS, 0);
            sp.edit().putString(KEY, sb.toString()).apply();
        } catch (Throwable t) {
            android.util.Log.w(TAG, "save overlay failed", t);
        }
    }

    public static List<String> extras(String pkg) {
        if (pkg == null) return null;
        Context ctx = appCtx();
        Map<String, List<String>> m = load(ctx);
        List<String> v = m.get(pkg);
        return (v == null || v.isEmpty()) ? null : v;
    }

    /** 把图标包的图标追加到既有图标列表后面（保留原图标，不替换，去重）。 */
    public static List<String> mergeIcons(String pkg, List<String> base) {
        List<String> ex = extras(pkg);
        if (ex == null || ex.isEmpty()) return base;
        List<String> out = new ArrayList<String>();
        if (base != null) {
            for (String s : base) {
                if (s != null && !out.contains(s)) out.add(s);
            }
        }
        for (String s : ex) {
            if (s != null && !out.contains(s)) out.add(s);
        }
        return out;
    }

    // ---------- appfilter 解析 ----------

    private static String extractPackage(String component) {
        if (component == null) return null;
        String s = component.trim();
        if (s.length() == 0) return null;
        int lb = s.indexOf('{');
        if (lb >= 0) {
            int rb = s.indexOf('}', lb);
            s = (rb > lb) ? s.substring(lb + 1, rb) : s.substring(lb + 1);
        }
        int slash = s.indexOf('/');
        if (slash >= 0) s = s.substring(0, slash);
        s = s.trim();
        return s.length() == 0 ? null : s;
    }

    private static void addEntry(Map<String, List<String>> m, String appPkg, String icon) {
        if (appPkg == null || icon == null) return;
        icon = icon.trim();
        if (icon.length() == 0) return;
        List<String> list = m.get(appPkg);
        if (list == null) { list = new ArrayList<String>(); m.put(appPkg, list); }
        if (!list.contains(icon)) list.add(icon);
    }

    private static void parse(XmlPullParser xp, Map<String, List<String>> out) {
        try {
            int type = xp.getEventType();
            while (type != XmlPullParser.END_DOCUMENT) {
                if (type == XmlPullParser.START_TAG && "item".equals(xp.getName())) {
                    String comp = xp.getAttributeValue(null, "component");
                    String drawable = xp.getAttributeValue(null, "drawable");
                    String appPkg = extractPackage(comp);
                    if (appPkg != null && drawable != null) addEntry(out, appPkg, drawable);
                }
                type = xp.next();
            }
        } catch (Throwable t) { }
    }

    private static Map<String, List<String>> readPack(Context ctx, PackageManager pm, ApplicationInfo ai) {
        Map<String, List<String>> out = new LinkedHashMap<String, List<String>>();
        if (ai == null) return out;
        String pkg = ai.packageName;
        // 1) res/xml/appfilter.xml
        try {
            Resources res = pm.getResourcesForApplication(ai);
            int id = res.getIdentifier("appfilter", "xml", pkg);
            if (id != 0) {
                XmlResourceParser xp = res.getXml(id);
                parse(xp, out);
                try { xp.close(); } catch (Throwable t) { }
            }
        } catch (Throwable t) { }
        if (!out.isEmpty()) return out;
        // 2) assets/appfilter.xml
        try {
            Context pc = ctx.createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY);
            InputStream in = pc.getAssets().open("appfilter.xml");
            try {
                XmlPullParser xp = android.util.Xml.newPullParser();
                xp.setInput(in, "utf-8");
                parse(xp, out);
            } finally {
                try { in.close(); } catch (Throwable t) { }
            }
        } catch (Throwable t) { }
        return out;
    }

    // ---------- 应用选中图标包 ----------

    public static int apply(Context ctx, String[] selected) {
        if (ctx == null || selected == null) return 0;
        Map<String, List<String>> cur = load(ctx);
        try {
            PackageManager pm = ctx.getPackageManager();
            for (String p : selected) {
                if (p == null || p.length() == 0) continue;
                ApplicationInfo ai;
                try { ai = pm.getApplicationInfo(p, 0); } catch (Throwable t) { continue; }
                Map<String, List<String>> m = readPack(ctx, pm, ai);
                for (Map.Entry<String, List<String>> e : m.entrySet()) {
                    List<String> dst = cur.get(e.getKey());
                    if (dst == null) { dst = new ArrayList<String>(); cur.put(e.getKey(), dst); }
                    for (String icon : e.getValue()) {
                        if (icon != null && !dst.contains(icon)) dst.add(icon);
                    }
                }
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, "apply packs failed", t);
        }
        save(ctx, cur);
        return cur.size();
    }

    /** 把 v1（单图标）覆盖表也并入 v2，保证老版本扫描结果不丢。 */
    public static void migrateLegacy(Context ctx) {
        if (ctx == null) return;
        try {
            SharedPreferences sp = ctx.getSharedPreferences("iconhub_pack_overlay", 0);
            String pk = sp.getString("packages", "");
            String ic = sp.getString("icons", "");
            if (pk == null || ic == null || pk.length() == 0 || ic.length() == 0) return;
            String[] pa = pk.split("\n");
            String[] ia = ic.split("\n");
            int n = Math.min(pa.length, ia.length);
            Map<String, List<String>> cur = load(ctx);
            boolean changed = false;
            for (int i = 0; i < n; i++) {
                String p = pa[i] == null ? "" : pa[i].trim();
                String s = ia[i] == null ? "" : ia[i].trim();
                if (p.length() == 0 || s.length() == 0) continue;
                List<String> dst = cur.get(p);
                if (dst == null) { dst = new ArrayList<String>(); cur.put(p, dst); }
                if (!dst.contains(s)) { dst.add(s); changed = true; }
            }
            if (changed) save(ctx, cur);
        } catch (Throwable t) { }
    }

    /** 入口：弹出多选对话框。 */
    public static void pick(Context ctx) {
        if (ctx == null) return;
        try {
            Intent i = new Intent(ctx, PackPickerActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable t) {
            android.util.Log.w(TAG, "launch picker failed", t);
            android.widget.Toast.makeText(ctx, "打开图标包选择失败: " + t, android.widget.Toast.LENGTH_LONG).show();
        }
    }
}
