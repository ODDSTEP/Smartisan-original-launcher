package o;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;

/** 从底部弹出的图标包多选面板：显示图标包图标与名称，支持多选合并适配。 */
public class PackPickerActivity extends Activity {
    private static final int ACCENT = 0xFFB43527;
    private static final int TEXT = 0xFF1F1F1F;
    private static final int SUB = 0xFF8A8A8A;
    private static final int LINE = 0xFFEAEAEA;

    private final ArrayList<String> pkgs = new ArrayList<String>();
    private final ArrayList<Boolean> checked = new ArrayList<Boolean>();
    private TextView applyBtn;
    private float d;
    private boolean applying;

    private int dp(float v) { return (int) (v * d + 0.5f); }

    private GradientDrawable round(int fill, int stroke, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radius);
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(LINE);
        return v;
    }

    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        d = getResources().getDisplayMetrics().density;
        try {
            Window w = getWindow();
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            lp.gravity = Gravity.BOTTOM;
            lp.dimAmount = 0.45f;
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setAttributes(lp);
        } catch (Throwable t) { }

        final Context app = getApplicationContext();
        ArrayList<String> found = PackExt.listPacks(this);
        if (found == null || found.isEmpty()) {
            Toast.makeText(app, "未发现已安装的图标包", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        try { PackExt.migrateLegacy(app); } catch (Throwable t) { }
        pkgs.addAll(found);
        for (int i = 0; i < pkgs.size(); i++) checked.add(Boolean.TRUE);

        // 全屏透明容器，点击空白关闭
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x00000000);
        root.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(0xFFFFFFFF);
        float topR = dp(24);
        sheetBg.setCornerRadii(new float[]{topR, topR, topR, topR, 0, 0, 0, 0});
        sheet.setBackground(sheetBg);
        sheet.setClickable(true);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        sheet.setLayoutParams(slp);
        sheet.setPadding(0, dp(10), 0, dp(12));

        // 顶部拖动条
        View handle = new View(this);
        GradientDrawable hbg = new GradientDrawable();
        hbg.setColor(0xFFD9D9D9);
        hbg.setCornerRadius(dp(2));
        handle.setBackground(hbg);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(38), dp(4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = dp(10);
        sheet.addView(handle, hlp);

        TextView title = new TextView(this);
        title.setText("选择图标包进行适配");
        title.setTextColor(TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(22), dp(4), dp(22), 0);
        sheet.addView(title);

        TextView sub = new TextView(this);
        sub.setText("可多选：图标包里的图标会合并到「可选图标样式」，不会覆盖原有图标");
        sub.setTextColor(SUB);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setPadding(dp(22), dp(5), dp(22), dp(12));
        sheet.addView(sub);

        sheet.addView(divider(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.6f))));

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(true);
        sv.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(4), 0, dp(4));
        sv.addView(list, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int maxList = (int) (getResources().getDisplayMetrics().heightPixels * 0.52f);
        int listH = Math.min(maxList, dp(64 + 66 * pkgs.size()));
        LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, listH);
        sheet.addView(sv, svlp);

        for (int i = 0; i < pkgs.size(); i++) {
            final int idx = i;
            final String pkg = pkgs.get(i);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(22), dp(10), dp(18), dp(10));
            row.setClickable(true);
            row.setBackgroundColor(0x00000000);

            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Drawable icon = null;
            try { icon = getPackageManager().getApplicationIcon(pkg); } catch (Throwable t) { }
            iv.setImageDrawable(icon);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(46), dp(46));
            ilp.rightMargin = dp(14);
            row.addView(iv, ilp);

            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView name = new TextView(this);
            String label = PackExt.labelOf(this, pkg);
            name.setText(label == null || label.length() == 0 ? pkg : label);
            name.setTextColor(TEXT);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(name);

            TextView pk = new TextView(this);
            pk.setText(pkg);
            pk.setTextColor(SUB);
            pk.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            pk.setSingleLine(true);
            pk.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            texts.addView(pk);
            row.addView(texts);

            final CheckBox cb = new CheckBox(this);
            cb.setChecked(true);
            cb.setClickable(false);
            cb.setFocusable(false);
            try { cb.setButtonTintList(ColorStateList.valueOf(ACCENT)); } catch (Throwable t) { }
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(42), dp(42));
            clp.leftMargin = dp(6);
            row.addView(cb, clp);

            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    boolean nv = !checked.get(idx).booleanValue();
                    checked.set(idx, Boolean.valueOf(nv));
                    cb.setChecked(nv);
                    updateApply();
                }
            });
            list.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (i + 1 < pkgs.size()) {
                View dv = divider();
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.6f)));
                dlp.leftMargin = dp(82);
                list.addView(dv, dlp);
            }
        }

        // 底部按钮
        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setGravity(Gravity.CENTER_VERTICAL);
        btns.setPadding(dp(20), dp(12), dp(20), dp(6));

        TextView cancel = new TextView(this);
        cancel.setText("取消");
        cancel.setTextColor(0xFF444444);
        cancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(round(0xFFFFFFFF, 0xFFDDDDDD, dp(14)));
        cancel.setClickable(true);
        cancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        b1.rightMargin = dp(10);
        btns.addView(cancel, b1);

        applyBtn = new TextView(this);
        applyBtn.setTextColor(0xFFFFFFFF);
        applyBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        applyBtn.setTypeface(Typeface.DEFAULT_BOLD);
        applyBtn.setGravity(Gravity.CENTER);
        applyBtn.setBackground(round(ACCENT, 0, dp(14)));
        applyBtn.setClickable(true);
        applyBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { applySelected(app); }
        });
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, dp(46), 1.4f);
        btns.addView(applyBtn, b2);
        sheet.addView(btns);

        root.addView(sheet);
        setContentView(root);
        updateApply();
    }

    private void updateApply() {
        if (applyBtn == null) return;
        if (applying) return;
        int n = 0;
        for (Boolean b : checked) if (b != null && b.booleanValue()) n++;
        applyBtn.setText(n > 0 ? "开始适配（" + n + "）" : "开始适配");
        applyBtn.setAlpha(n > 0 ? 1f : 0.45f);
    }

    private void applySelected(final Context app) {
        if (applying) return;
        final ArrayList<String> sel = new ArrayList<String>();
        for (int i = 0; i < pkgs.size() && i < checked.size(); i++) {
            if (checked.get(i) != null && checked.get(i).booleanValue()) sel.add(pkgs.get(i));
        }
        if (sel.isEmpty()) {
            Toast.makeText(app, "未选择任何图标包", Toast.LENGTH_SHORT).show();
            return;
        }
        applying = true;
        if (applyBtn != null) {
            applyBtn.setText("正在适配…");
            applyBtn.setAlpha(0.7f);
        }
        new Thread(new Runnable() {
            public void run() {
                int total;
                try {
                    total = PackExt.apply(app, sel.toArray(new String[sel.size()]));
                } catch (Throwable t) {
                    total = -1;
                }
                final int res = total;
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (res < 0) {
                            Toast.makeText(app, "适配失败，请查看诊断日志", Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(app, "适配完成：" + res + " 个应用已关联图标包", Toast.LENGTH_LONG).show();
                            try { IconPick.refreshApps(); } catch (Throwable t) { }
                        }
                        finish();
                    }
                });
            }
        }).start();
    }
}
