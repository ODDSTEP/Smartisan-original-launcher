package o;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** 本机应用列表缓存：启动时先显示上次结果，后台扫描有新应用/卸载后再更新。 */
public final class AppCache {
    private static final String DIR = "iconhub_app_cache";
    private static final String FILE = "installed_apps_v1.json";

    private AppCache() {}

    private static File cacheFile(Context ctx) {
        return new File(new File(ctx.getFilesDir(), DIR), FILE);
    }

    public static void save(Context ctx, List list) {
        if (ctx == null || list == null) return;
        try {
            JSONArray arr = new JSONArray();
            for (Object o : list) {
                if (!(o instanceof WM)) continue;
                WM w = (WM) o;
                if (w == null || w.a == null) continue;
                JSONObject j = new JSONObject();
                j.put("a", w.a);
                j.put("b", nv(w.b));
                j.put("c", nv(w.c));
                j.put("e", nv(w.e));
                j.put("f", nv(w.f));
                j.put("g", nv(w.g));
                JSONArray hs = new JSONArray();
                if (w.h != null) {
                    for (Object x : w.h) if (x instanceof String) hs.put(x);
                }
                j.put("h", hs);
                j.put("i", w.i);
                j.put("j", nv(w.j));
                j.put("k", nv(w.k));
                j.put("l", nv(w.l));
                j.put("m", w.m);
                arr.put(j);
            }
            File dir = new File(ctx.getFilesDir(), DIR);
            if (!dir.isDirectory()) dir.mkdirs();
            File out = cacheFile(ctx);
            File tmp = new File(dir, FILE + ".tmp");
            FileOutputStream fos = new FileOutputStream(tmp);
            try {
                fos.write(arr.toString().getBytes(StandardCharsets.UTF_8));
                fos.flush();
            } finally {
                try { fos.close(); } catch (Throwable t) { }
            }
            if (!tmp.renameTo(out)) {
                FileOutputStream f2 = new FileOutputStream(out);
                try {
                    f2.write(arr.toString().getBytes(StandardCharsets.UTF_8));
                    f2.flush();
                } finally {
                    try { f2.close(); } catch (Throwable t) { }
                }
                tmp.delete();
            }
        } catch (Throwable t) { }
    }

    private static Object nv(String s) {
        return s == null ? JSONObject.NULL : s;
    }

    private static String str(JSONObject j, String k) {
        if (j == null || j.isNull(k)) return null;
        String v = j.optString(k, null);
        return (v != null && v.length() == 0) ? null : v;
    }

    public static ArrayList<WM> load(Context ctx) {
        ArrayList<WM> out = new ArrayList<WM>();
        if (ctx == null) return out;
        try {
            File f = cacheFile(ctx);
            if (!f.isFile() || f.length() <= 0) return out;
            FileInputStream fin = new FileInputStream(f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = fin.read(buf)) > 0) bos.write(buf, 0, n);
            fin.close();
            JSONArray arr = new JSONArray(new String(bos.toByteArray(), StandardCharsets.UTF_8));
            for (int idx = 0; idx < arr.length(); idx++) {
                JSONObject j = arr.optJSONObject(idx);
                if (j == null) continue;
                String a = str(j, "a");
                if (a == null || a.length() == 0) continue;
                String c = str(j, "c");
                if (c == null) c = a;
                ArrayList<String> h = new ArrayList<String>();
                JSONArray hs = j.optJSONArray("h");
                if (hs != null) {
                    for (int k = 0; k < hs.length(); k++) {
                        String s = hs.optString(k, null);
                        if (s != null && s.length() > 0) h.add(s);
                    }
                }
                out.add(new WM(
                        a, str(j, "b"), c, (E6) null,
                        str(j, "e"), str(j, "f"), str(j, "g"), h,
                        j.optBoolean("i", false), str(j, "j"), str(j, "k"),
                        str(j, "l"), j.optBoolean("m", false)
                ));
            }
        } catch (Throwable t) { }
        return out;
    }

    /** 启动时若内存里还没有应用列表，先把上次缓存发布到 UI 状态，避免显示“正在读取本机应用”。 */
    public static void preload(ON on) {
        if (on == null) return;
        try {
            cN cur = (cN) on.e.getValue();
            if (cur != null && cur.a != null && !cur.a.isEmpty()) return;
            ArrayList<WM> cached = load(on.b);
            if (cached.isEmpty()) return;
            while (true) {
                Object v = on.e.getValue();
                cN s = (cN) v;
                if (s.a != null && !s.a.isEmpty()) return;
                ArrayList filtered = (s.c == null || s.d == null) ? cached : ON.g(cached, s.c, s.d);
                cN next = new cN(cached, filtered, s.c, s.d, false, s.f, s.g, s.h, s.i, s.j, s.k, s.l, s.m);
                if (on.e.k(v, next)) break;
            }
        } catch (Throwable t) { }
    }
}
