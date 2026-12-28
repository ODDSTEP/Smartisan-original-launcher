package o;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** 关于页作者主页跳转。 */
public final class AboutActions {
    private static final String COOLAPK_PKG = "com.coolapk.market";
    private static final String URL = "https://www.coolapk.com/u/2395658";

    private AboutActions() {}

    public static void openCoolapk(Context ctx) {
        if (ctx == null) return;
        // 1) 优先用酷安 App 打开作者主页
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(URL));
            i.setPackage(COOLAPK_PKG);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return;
        } catch (Throwable t) { }
        // 2) 尝试酷安 scheme
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("coolapk://user/2395658"));
            i.setPackage(COOLAPK_PKG);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return;
        } catch (Throwable t) { }
        // 3) 未安装酷安：用浏览器打开主页
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(URL));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable t) { }
    }
}
