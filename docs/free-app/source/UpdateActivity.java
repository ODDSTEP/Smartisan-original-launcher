package o;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 检查更新发现新版本时的版本信息页，点击即可前往 GitHub 下载。 */
public class UpdateActivity extends Activity {
    private static final int BG = 0xFFF5F5F5;
    private static final int CARD = 0xFFFFFFFF;
    private static final int TEXT = 0xFF1A1A1A;
    private static final int SUB = 0xFF8A8A8A;
    private static final int CORAL = 0xFFB43527;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            getWindow().setStatusBarColor(Color.WHITE);
            getWindow().setNavigationBarColor(Color.WHITE);
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            getWindow().getDecorView().setSystemUiVisibility(flags);
        } catch (Throwable t) { }
        final String version = getIntent().getStringExtra("version");
        final String current = getIntent().getStringExtra("current");
        final String notes = getIntent().getStringExtra("notes");
        final String url = getIntent().getStringExtra("url");
        final String page = getIntent().getStringExtra("page");
        RunLog.log("Update", "打开更新页：v" + current + " -> v" + version + " url=" + url);
        setContentView(build(version == null ? "" : version, current == null ? "" : current,
                notes == null ? "" : notes, url == null ? "" : url, page == null ? "" : page));
    }

    private View build(final String version, final String current, final String notes,
                       final String url, final String page) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        FrameLayout bar = new FrameLayout(this);
        bar.setBackgroundColor(Color.WHITE);
        root.addView(bar, new LinearLayout.LayoutParams(-1, dp(52)));
        final View back = new View(this) {
            @Override protected void onDraw(android.graphics.Canvas canvas) {
                android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                p.setColor(0xFF1A1A1A);
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setStrokeWidth(dpF(1.8f));
                p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
                float cx = getWidth() * 0.5f;
                float cy = getHeight() * 0.5f;
                float l = cx - dpF(5f), r = cx + dpF(5f);
                canvas.drawLine(r, cy - dpF(7f), l, cy, p);
                canvas.drawLine(l, cy, r, cy + dpF(7f), p);
            }
        };
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(44), dp(52));
        blp.gravity = Gravity.START;
        blp.leftMargin = dp(6);
        bar.addView(back, blp);
        TextView title = text("检查更新", 17, 0xFF111111, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(-2, -1);
        tlp.gravity = Gravity.CENTER;
        bar.addView(title, tlp);
        View d = new View(this);
        d.setBackgroundColor(0xFFEAE8E5);
        root.addView(d, new LinearLayout.LayoutParams(-1, dp(1)));

        ScrollView sv = new ScrollView(this);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1f);
        root.addView(sv, slp);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(16), dp(16), dp(28));
        sv.addView(c, new ViewGroup.LayoutParams(-1, -2));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(16));
        g.setStroke(dp(1), 0xFFE9E9E9);
        card.setBackground(g);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        c.addView(card, new LinearLayout.LayoutParams(-1, -2));

        card.addView(text("发现新版本", 14, SUB, Typeface.NORMAL));
        TextView vv = text("v" + version, 26, TEXT, Typeface.BOLD);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-1, -2);
        vlp.topMargin = dp(4);
        card.addView(vv, vlp);
        TextView cv = text("当前版本 v" + current + " · 来自 GitHub 仓库 ODDSTEP/Smartisan-original-launcher", 12, SUB, Typeface.NORMAL);
        cv.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = dp(8);
        card.addView(cv, clp);

        View line = new View(this);
        line.setBackgroundColor(0xFFF0EEEC);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, dp(1));
        llp.topMargin = dp(14);
        card.addView(line, llp);

        TextView nh = text("更新内容", 15, TEXT, Typeface.BOLD);
        LinearLayout.LayoutParams nhlp = new LinearLayout.LayoutParams(-1, -2);
        nhlp.topMargin = dp(14);
        card.addView(nh, nhlp);
        TextView nv = text(notes.length() == 0 ? "优化图标加载与候选样式切换，新增日志记录与 GitHub 检查更新。" : notes, 13, 0xFF555555, Typeface.NORMAL);
        nv.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams nvlp = new LinearLayout.LayoutParams(-1, -2);
        nvlp.topMargin = dp(8);
        card.addView(nv, nvlp);

        // 立即下载
        TextView dl = new TextView(this);
        dl.setText("立即下载更新");
        dl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        dl.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        dl.setTextColor(Color.WHITE);
        dl.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CORAL);
        bg.setCornerRadius(dp(14));
        dl.setBackground(bg);
        dl.setPadding(0, dp(15), 0, dp(15));
        dl.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String target = url.length() > 0 ? url : page;
                if (target.length() == 0) target = "https://github.com/" + UpdateChecker.REPO + "/releases/latest";
                RunLog.log("Update", "用户点击下载更新：" + target);
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(target));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Throwable t) {
                    RunLog.logThrowable("Update", t);
                }
            }
        });
        LinearLayout.LayoutParams dllp = new LinearLayout.LayoutParams(-1, -2);
        dllp.topMargin = dp(20);
        c.addView(dl, dllp);

        // 查看发布页
        TextView pg = new TextView(this);
        pg.setText("查看 GitHub 发布页");
        pg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        pg.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        pg.setTextColor(TEXT);
        pg.setGravity(Gravity.CENTER);
        GradientDrawable bg2 = new GradientDrawable();
        bg2.setColor(CARD);
        bg2.setCornerRadius(dp(14));
        bg2.setStroke(dp(1), 0xFFDDDAD5);
        pg.setBackground(bg2);
        pg.setPadding(0, dp(14), 0, dp(14));
        pg.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String target = page.length() > 0 ? page : url;
                if (target.length() == 0) target = "https://github.com/" + UpdateChecker.REPO + "/releases/latest";
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(target));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Throwable t) { }
            }
        });
        LinearLayout.LayoutParams pglp = new LinearLayout.LayoutParams(-1, -2);
        pglp.topMargin = dp(10);
        c.addView(pg, pglp);

        TextView note = text("下载的 APK 可直接覆盖安装，数据与已选图标不会丢失。", 12, SUB, Typeface.NORMAL);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = dp(12);
        nlp.leftMargin = dp(4);
        c.addView(note, nlp);

        return root;
    }

    private TextView text(String s, float sp, int color, int style) {
        TextView t = new TextView(this);
        t.setText(s == null ? "" : s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.DEFAULT, style);
        return t;
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private float dpF(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
