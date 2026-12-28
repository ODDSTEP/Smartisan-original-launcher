package o;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** 我的 → 日志记录：记录运行日志开关 + 打包分享日志。 */
public class LogActivity extends Activity {
    private static final int BG = 0xFFF5F5F5;
    private static final int CARD = 0xFFFFFFFF;
    private static final int TEXT = 0xFF1A1A1A;
    private static final int SUB = 0xFF8A8A8A;
    private static final int CORAL = 0xFFB43527;
    private static final int LINE = 0xFFF0EEEC;

    private Switch logSwitch;
    private TextView statsView;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            getWindow().setStatusBarColor(Color.WHITE);
            getWindow().setNavigationBarColor(Color.WHITE);
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            getWindow().getDecorView().setSystemUiVisibility(flags);
        } catch (Throwable t) { }
        RunLog.log("LogPage", "打开日志记录页面");
        setContentView(build());
    }

    @Override protected void onResume() {
        super.onResume();
        refreshStats();
    }

    private View build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        // 顶栏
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
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(44), dp(52));
        blp.gravity = Gravity.START;
        blp.leftMargin = dp(6);
        bar.addView(back, blp);

        TextView title = text("日志记录", 17, 0xFF111111, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(-2, -1);
        tlp.gravity = Gravity.CENTER;
        bar.addView(title, tlp);

        View divider = new View(this);
        divider.setBackgroundColor(0xFFEAE8E5);
        root.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1f);
        root.addView(sv, slp);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(14), dp(16), dp(28));
        sv.addView(content, new ViewGroup.LayoutParams(-1, -2));

        // 卡片一：记录运行日志开关
        LinearLayout card1 = card();
        card1.setOrientation(LinearLayout.HORIZONTAL);
        card1.setGravity(Gravity.CENTER_VERTICAL);
        card1.setPadding(dp(16), dp(14), dp(12), dp(14));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        card1.addView(left, new LinearLayout.LayoutParams(0, -2, 1f));
        left.addView(text("记录运行日志", 16, TEXT, Typeface.BOLD));
        TextView sub1 = text("默认开启，详细记录启动、页面、网络请求、图标加载与异常，便于排查问题", 12, SUB, Typeface.NORMAL);
        sub1.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams s1lp = new LinearLayout.LayoutParams(-1, -2);
        s1lp.topMargin = dp(5);
        left.addView(sub1, s1lp);

        logSwitch = new Switch(this);
        logSwitch.setShowText(false);
        logSwitch.setChecked(RunLog.isEnabled(this));
        try {
            logSwitch.setThumbTintList(ColorStateList.valueOf(CORAL));
            logSwitch.setTrackTintList(ColorStateList.valueOf(0xFFE3D6D3));
        } catch (Throwable t) { }
        logSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                RunLog.setEnabled(LogActivity.this, isChecked);
                RunLog.log("LogPage", "记录运行日志：" + (isChecked ? "开启" : "关闭"));
                refreshStats();
                android.widget.Toast.makeText(LogActivity.this, isChecked ? "已开启运行日志记录" : "已关闭运行日志记录", android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        card1.addView(logSwitch, new LinearLayout.LayoutParams(-2, -2));
        card1.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { logSwitch.toggle(); }
        });
        LinearLayout.LayoutParams c1lp = new LinearLayout.LayoutParams(-1, -2);
        content.addView(card1, c1lp);

        // 卡片二：打包分享日志
        LinearLayout card2 = card();
        card2.setOrientation(LinearLayout.VERTICAL);
        card2.setClickable(true);
        card2.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                RunLog.shareLogs(LogActivity.this);
            }
        });
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        row2.setPadding(dp(16), dp(14), dp(12), dp(14));
        card2.addView(row2, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout left2 = new LinearLayout(this);
        left2.setOrientation(LinearLayout.VERTICAL);
        row2.addView(left2, new LinearLayout.LayoutParams(0, -2, 1f));
        left2.addView(text("打包分享日志", 16, TEXT, Typeface.BOLD));
        TextView sub2 = text("将运行日志与崩溃日志打包为 ZIP 分享；选择邮箱时将自动作为附件，并填写收件人 1435568047@qq.com", 12, SUB, Typeface.NORMAL);
        sub2.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams s2lp = new LinearLayout.LayoutParams(-1, -2);
        s2lp.topMargin = dp(5);
        left2.addView(sub2, s2lp);

        TextView arrow = text("›", 22, 0xFFA0A0A0, Typeface.NORMAL);
        arrow.setGravity(Gravity.CENTER);
        row2.addView(arrow, new LinearLayout.LayoutParams(dp(26), -2));

        statsView = text("", 12, SUB, Typeface.NORMAL);
        statsView.setPadding(dp(16), dp(10), dp(16), dp(12));
        View line = new View(this);
        line.setBackgroundColor(LINE);
        card2.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
        card2.addView(statsView, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout.LayoutParams c2lp = new LinearLayout.LayoutParams(-1, -2);
        c2lp.topMargin = dp(12);
        content.addView(card2, c2lp);

        TextView note = text("日志仅保存在本机，不会自动上传；只有你主动点击「打包分享日志」并选择分享目标时才会发出。", 12, SUB, Typeface.NORMAL);
        note.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = dp(14);
        nlp.leftMargin = dp(4);
        nlp.rightMargin = dp(4);
        content.addView(note, nlp);

        refreshStats();
        return root;
    }

    private void refreshStats() {
        if (statsView == null) return;
        statsView.setText(RunLog.statsText(this));
    }

    private LinearLayout card() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(16));
        g.setStroke(dp(1), 0xFFE9E9E9);
        v.setBackground(g);
        try { v.setElevation(dp(1)); } catch (Throwable t) { }
        return v;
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
