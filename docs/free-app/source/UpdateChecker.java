package o;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** 检查更新：连接 ODDSTEP/Smartisan-original-launcher 的 GitHub Release（及 update.json 兜底）。 */
public final class UpdateChecker {
    public static final String REPO = "ODDSTEP/Smartisan-original-launcher";
    private static final String API_LATEST = "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final String[] MANIFEST_URLS = new String[]{
            "https://raw.githubusercontent.com/" + REPO + "/main/update.json",
            "https://cdn.jsdelivr.net/gh/" + REPO + "@main/update.json",
            "https://ghproxy.net/https://raw.githubusercontent.com/" + REPO + "/main/update.json",
            "https://gh-proxy.com/https://raw.githubusercontent.com/" + REPO + "/main/update.json"
    };
    private static final String RELEASES_PAGE = "https://github.com/" + REPO + "/releases/latest";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile boolean running = false;

    private UpdateChecker() { }

    public static String currentVersionName(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return pi.versionName == null ? "0" : pi.versionName;
        } catch (Throwable t) {
            return "0";
        }
    }

    public static void check(final Context context) {
        final Context ctx = context != null ? context : IconPick.ctx();
        if (ctx == null) return;
        if (running) {
            MAIN.post(new Runnable() {
                @Override public void run() {
                    try { Toast.makeText(ctx, "正在检查更新…", Toast.LENGTH_SHORT).show(); } catch (Throwable t) { }
                }
            });
            return;
        }
        running = true;
        final String current = currentVersionName(ctx);
        RunLog.log("Update", "检查更新：当前版本 v" + current + "，仓库 " + REPO);
        MAIN.post(new Runnable() {
            @Override public void run() {
                try { Toast.makeText(ctx, "正在检查更新…", Toast.LENGTH_SHORT).show(); } catch (Throwable t) { }
            }
        });
        Thread th = new Thread(new Runnable() {
            @Override public void run() {
                Result r = null;
                String err = null;
                try {
                    r = fetchLatest(ctx);
                } catch (Throwable t) {
                    err = t.getClass().getSimpleName() + ": " + t.getMessage();
                    RunLog.logThrowable("Update", t);
                }
                final Result result = r;
                final String error = err;
                MAIN.post(new Runnable() {
                    @Override public void run() {
                        running = false;
                        try {
                            handleResult(ctx, current, result, error);
                        } catch (Throwable t) {
                            RunLog.logThrowable("Update", t);
                            Toast.makeText(ctx, "检查更新失败", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        }, "IconHub-UpdateCheck");
        th.start();
    }

    private static final class Result {
        String versionName = "";
        long versionCode = 0;
        String downloadUrl = "";
        String notes = "";
        String pageUrl = RELEASES_PAGE;
        String source = "";
    }

    private static Result fetchLatest(Context ctx) throws Exception {
        String apiError = null;
        try {
            String body = httpGet(API_LATEST, 7000, 9000, "application/vnd.github+json");
            Result r = parseRelease(body);
            if (r != null && r.versionName.length() > 0) {
                r.source = "github-api";
                RunLog.log("Update", "GitHub API 返回最新版本 v" + r.versionName + " url=" + r.downloadUrl);
                return r;
            }
        } catch (Throwable t) {
            apiError = t.getClass().getSimpleName() + ": " + t.getMessage();
            RunLog.log("Update", "GitHub API 请求失败：" + apiError);
        }
        String manifestError = null;
        for (String url : MANIFEST_URLS) {
            try {
                String body = httpGet(url, 6000, 8000, "application/json");
                Result r = parseManifest(body);
                if (r != null && r.versionName.length() > 0) {
                    r.source = "manifest:" + url;
                    RunLog.log("Update", "update.json 返回最新版本 v" + r.versionName + " url=" + r.downloadUrl);
                    return r;
                }
            } catch (Throwable t) {
                manifestError = t.getClass().getSimpleName() + ": " + t.getMessage();
                RunLog.log("Update", "update.json 请求失败 " + url + " -> " + manifestError);
            }
        }
        throw new Exception("无法连接 GitHub 仓库" + (apiError != null ? "；API: " + apiError : "") + (manifestError != null ? "；清单: " + manifestError : ""));
    }

    private static Result parseRelease(String body) throws Exception {
        JSONObject root = new JSONObject(body);
        Result r = new Result();
        String tag = root.optString("tag_name", "").trim();
        if (tag.startsWith("v") || tag.startsWith("V")) tag = tag.substring(1);
        r.versionName = tag;
        r.notes = root.optString("body", "");
        r.pageUrl = root.optString("html_url", RELEASES_PAGE);
        long code = parseCodeFromTag(r.versionName);
        if (code > 0) r.versionCode = code;
        JSONArray assets = root.optJSONArray("assets");
        if (assets != null) {
            String best = null;
            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.optJSONObject(i);
                if (a == null) continue;
                String name = a.optString("name", "");
                if (!name.toLowerCase(Locale.US).endsWith(".apk")) continue;
                String u = a.optString("browser_download_url", "");
                if (u.length() == 0) continue;
                if (best == null || name.toLowerCase(Locale.US).contains("smartisaniconhub")) {
                    best = u;
                }
            }
            if (best != null) r.downloadUrl = best;
        }
        if (r.downloadUrl.length() == 0) r.downloadUrl = r.pageUrl;
        return r;
    }

    private static Result parseManifest(String body) throws Exception {
        JSONObject root = new JSONObject(body);
        Result r = new Result();
        r.versionName = root.optString("versionName", "").trim();
        if (r.versionName.startsWith("v") || r.versionName.startsWith("V")) r.versionName = r.versionName.substring(1);
        r.versionCode = root.optLong("versionCode", 0L);
        r.downloadUrl = root.optString("downloadUrl", "").trim();
        r.notes = root.optString("notes", "");
        r.pageUrl = root.optString("pageUrl", RELEASES_PAGE);
        if (r.downloadUrl.length() == 0) r.downloadUrl = r.pageUrl.length() > 0 ? r.pageUrl : RELEASES_PAGE;
        if (r.pageUrl.length() == 0) r.pageUrl = RELEASES_PAGE;
        return r;
    }

    private static long parseCodeFromTag(String v) {
        // tag 里可能带构建号后缀（如 1.2.24+101），忽略
        return 0;
    }

    private static void handleResult(Context ctx, String current, Result r, String error) {
        if (error != null || r == null) {
            String msg = "检查更新失败：" + (error == null ? "无返回" : error);
            RunLog.log("Update", msg);
            Toast.makeText(ctx, "检查更新失败，请检查网络（详情已写入运行日志）", Toast.LENGTH_LONG).show();
            return;
        }
        int cmp = compareVersion(r.versionName, current);
        RunLog.log("Update", "版本比较：本地 v" + current + " / 最新 v" + r.versionName + " => " + cmp);
        if (cmp <= 0) {
            Toast.makeText(ctx, "当前已是最新版本 v" + current, Toast.LENGTH_SHORT).show();
            return;
        }
        RunLog.log("Update", "发现新版本 v" + r.versionName + "，打开更新页面");
        Intent i = new Intent(ctx, UpdateActivity.class);
        i.putExtra("version", r.versionName);
        i.putExtra("current", current);
        i.putExtra("notes", r.notes);
        i.putExtra("url", r.downloadUrl);
        i.putExtra("page", r.pageUrl);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ctx.startActivity(i);
        } catch (Throwable t) {
            RunLog.logThrowable("Update", t);
            Toast.makeText(ctx, "发现新版本 v" + r.versionName, Toast.LENGTH_LONG).show();
        }
    }

    /** 返回 >0 表示 a 比 b 新。 */
    public static int compareVersion(String a, String b) {
        int[] pa = parseParts(a);
        int[] pb = parseParts(b);
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int x = i < pa.length ? pa[i] : 0;
            int y = i < pb.length ? pb[i] : 0;
            if (x != y) return x > y ? 1 : -1;
        }
        return 0;
    }

    private static int[] parseParts(String v) {
        if (v == null) return new int[0];
        String s = v.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        StringBuilder cur = new StringBuilder();
        java.util.ArrayList<Integer> list = new java.util.ArrayList<Integer>();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') {
                cur.append(ch);
            } else {
                if (cur.length() > 0) {
                    try { list.add(Integer.parseInt(cur.toString())); } catch (Throwable t) { list.add(0); }
                    cur.setLength(0);
                }
                if (ch == '-' || ch == '+') break;
            }
        }
        if (cur.length() > 0) {
            try { list.add(Integer.parseInt(cur.toString())); } catch (Throwable t) { list.add(0); }
        }
        int[] out = new int[list.size()];
        for (int i = 0; i < out.length; i++) out[i] = list.get(i);
        return out;
    }

    private static String httpGet(String urlStr, int connectMs, int readMs, String accept) throws Exception {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(urlStr).openConnection();
            c.setConnectTimeout(connectMs);
            c.setReadTimeout(readMs);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", "SmartisanIconHub/" + "1.2.24");
            c.setRequestProperty("Accept", accept);
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            int total = 0;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > 512 * 1024) break;
                bos.write(buf, 0, n);
            }
            try { in.close(); } catch (Throwable t) { }
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            try { if (c != null) c.disconnect(); } catch (Throwable t) { }
        }
    }
}
