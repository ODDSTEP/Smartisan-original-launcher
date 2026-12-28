package o;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** 在线图库匹配结果：样式列表 + 图标详情（候选样式可原地切换）。 */
public class IconPickGalleryActivity extends Activity {

    private static final int BG = 0xFFF5F5F5;
    private static final int CARD = 0xFFFFFFFF;
    private static final int TEXT = 0xFF1A1A1A;
    private static final int SUB = 0xFF8A8A8A;
    private static final int CORAL = 0xFFB43527;
    private static final int CORAL_BG = 0xFFFBEBE8;
    private static final int TAG_BG = 0xFFF0F0F0;

    private static final ExecutorService EXEC = Executors.newFixedThreadPool(4);
    private static final ExecutorService FETCH = Executors.newFixedThreadPool(8);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> MEM = new LruCache<String, Bitmap>(64);
    private static volatile int preferred = 0;

    private static final String[] RAW_BASES = new String[]{
            "https://cdn.jsdelivr.net/gh/ODDSTEP/smartisan-icons-v2@main/icons/drawable/",
            "https://fastly.jsdelivr.net/gh/ODDSTEP/smartisan-icons-v2@main/icons/drawable/",
            "https://gcore.jsdelivr.net/gh/ODDSTEP/smartisan-icons-v2@main/icons/drawable/",
            "https://raw.githubusercontent.com/ODDSTEP/smartisan-icons-v2/main/icons/drawable/",
            "https://ghproxy.net/https://raw.githubusercontent.com/ODDSTEP/smartisan-icons-v2/main/icons/drawable/",
            "https://gh-proxy.com/https://raw.githubusercontent.com/ODDSTEP/smartisan-icons-v2/main/icons/drawable/",
            "https://raw.gitmirror.com/ODDSTEP/smartisan-icons-v2/main/icons/drawable/",
            "https://cdn.statically.io/gh/ODDSTEP/smartisan-icons-v2/main/icons/drawable/",
            "https://raw.githubusercontent.com/ODDSTEP/smartisan-icons/main/icons/drawable/"
    };

    private interface SizeCb { void onBitmap(Bitmap b); }

    private wj detail;
    private Bitmap originalIcon;
    private List<wj> detailList = new ArrayList<wj>();

    // 详情页动态控件
    private ImageView dBigIcon;
    private TextView dSizeVal;
    private LinearLayout dBadges;
    private final List<LinearLayout> variantBoxes = new ArrayList<LinearLayout>();
    private final List<TextView> variantNames = new ArrayList<TextView>();
    private final List<String> variantIds = new ArrayList<String>();
    private TextView dBaseName;
    private TextView dBasePkg;
    private TextView dBaseStatus;
    private TextView dAuthorCreator;
    private TextView dAuthorTime;
    private TextView dUseBtn;
    private String label = "应用";

    private static final class FetchRes {
        int idx;
        byte[] data;
        FetchRes(int idx, byte[] data) { this.idx = idx; this.data = data; }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            getWindow().setStatusBarColor(Color.WHITE);
            getWindow().setNavigationBarColor(Color.WHITE);
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            getWindow().getDecorView().setSystemUiVisibility(flags);
        } catch (Throwable t) { }
        WM app = IconPick.matchApp();
        if (app == null || TextUtils.isEmpty(app.a)) {
            IconPick.restoreMatchContext();
            app = IconPick.matchApp();
        }
        if (app != null && app.a != null) {
            try {
                PackageManager pm = getPackageManager();
                Drawable d = pm.getApplicationIcon(app.a);
                if (d != null) originalIcon = drawableToBitmap(d, 144);
            } catch (Throwable t) { }
        }
        RunLog.log("Gallery", "打开应用图标页 app=" + (app == null ? "?" : app.a) + " candidates=" + IconPick.matchList().size());
        showList();
    }

    @Override public void onBackPressed() {
        if (detail != null) {
            detail = null;
            clearDetailRefs();
            showList();
        } else {
            super.onBackPressed();
        }
    }

    private void clearDetailRefs() {
        dBigIcon = null;
        dSizeVal = null;
        dBadges = null;
        variantBoxes.clear();
        variantNames.clear();
        variantIds.clear();
        dBaseName = null;
        dBasePkg = null;
        dBaseStatus = null;
        dAuthorCreator = null;
        dAuthorTime = null;
        dUseBtn = null;
    }

    // ---------- 页面骨架 ----------

    private LinearLayout page(String title, String right, View.OnClickListener rightClick) {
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
                p.setStrokeWidth(dp(1.8f));
                p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
                float cx = getWidth() * 0.5f;
                float cy = getHeight() * 0.5f;
                float l = cx - dp(5f), r = cx + dp(5f);
                canvas.drawLine(r, cy - dp(7f), l, cy, p);
                canvas.drawLine(l, cy, r, cy + dp(7f), p);
            }
        };
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onBackPressed(); }
        });
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(44), dp(52));
        blp.gravity = Gravity.START;
        blp.leftMargin = dp(6);
        bar.addView(back, blp);

        TextView tv = text(title, 17, 0xFF111111, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(-2, -1);
        tlp.gravity = Gravity.CENTER;
        bar.addView(tv, tlp);

        if (right != null) {
            TextView rt = text(right, 15, CORAL, Typeface.BOLD);
            rt.setPadding(dp(16), 0, dp(16), 0);
            rt.setGravity(Gravity.CENTER_VERTICAL);
            rt.setOnClickListener(rightClick);
            FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(-2, -1);
            rlp.gravity = Gravity.END;
            bar.addView(rt, rlp);
        }

        View line = new View(this);
        line.setBackgroundColor(0xFFEAE8E5);
        root.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, 0, 1f);
        root.addView(sv, slp);
        sv.setTag("scroll");
        return root;
    }

    private LinearLayout content(LinearLayout root) {
        ScrollView sv = (ScrollView) root.findViewWithTag("scroll");
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(12), dp(16), dp(28));
        sv.addView(c, new ViewGroup.LayoutParams(-1, -2));
        return c;
    }

    // ---------- 列表页 ----------

    private void showList() {
        detail = null;
        WM app = IconPick.matchApp();
        label = IconPick.matchLabelText();
        if (TextUtils.isEmpty(label)) label = app != null ? app.c : "应用";
        final List<wj> list = IconPick.matchList();

        LinearLayout root = page("应用图标", "恢复默认", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (IconPick.restoreOriginalIcon(true)) showList();
            }
        });
        LinearLayout c = content(root);

        // 应用卡片
        LinearLayout appCard = card(0, 0);
        appCard.setOrientation(LinearLayout.HORIZONTAL);
        appCard.setGravity(Gravity.CENTER_VERTICAL);
        appCard.setPadding(dp(14), dp(13), dp(14), dp(13));
        ImageView appIcon = new ImageView(this);
        appIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        appIcon.setPadding(dp(6), dp(6), dp(6), dp(6));
        appIcon.setBackground(round(0xFFF7F6F4, 12, 0xFFE6E4E1, 1));
        if (originalIcon != null) appIcon.setImageBitmap(originalIcon);
        appCard.addView(appIcon, new LinearLayout.LayoutParams(dp(56), dp(56)));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, -2, 1f);
        ilp.leftMargin = dp(12);
        appCard.addView(info, ilp);
        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        nameRow.addView(text(label, 18, TEXT, Typeface.BOLD));
        TextView badge = tag(list.isEmpty() ? "图库未收录" : "图库已收录", 0xFF666666, TAG_BG);
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(-2, -2);
        blp2.leftMargin = dp(8);
        nameRow.addView(badge, blp2);
        info.addView(nameRow);
        if (app != null && !TextUtils.isEmpty(app.a)) {
            TextView pkg = text(app.a, 12, SUB, Typeface.NORMAL);
            pkg.setSingleLine(true);
            pkg.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
            plp.topMargin = dp(4);
            info.addView(pkg, plp);
        }
        TextView hint = text(IconPick.isMatchOriginal() ? "当前使用原图标 · 点击下方样式可切换" : "点击样式可查看详情并选用", 12, SUB, Typeface.NORMAL);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.topMargin = dp(3);
        info.addView(hint, hlp);
        c.addView(appCard, matchWrap(0));

        // 分区标题
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams h2 = new LinearLayout.LayoutParams(-1, -2);
        h2.topMargin = dp(16);
        h2.bottomMargin = dp(8);
        head.setPadding(dp(4), 0, dp(4), 0);
        head.addView(text("可选图标样式", 15, TEXT, Typeface.BOLD), new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(text("共 " + list.size() + " 款样式", 13, SUB, Typeface.NORMAL));
        c.addView(head, h2);

        if (list.isEmpty()) {
            TextView empty = text("暂无可选样式", 14, SUB, Typeface.NORMAL);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(32), 0, dp(32));
            c.addView(empty, matchWrap(0));
        } else {
            for (int i = 0; i < list.size(); i++) {
                wj w = list.get(i);
                addStyleRow(c, w, IconPick.isMatchCurrent(w));
            }
        }

        // 取消适配 / 原图标
        TextView cancel = new TextView(this);
        cancel.setText("使用原图标（取消适配）");
        cancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        cancel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        cancel.setTextColor(TEXT);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(round(CARD, 14, 0xFFDDDAD5, 1));
        cancel.setPadding(0, dp(14), 0, dp(14));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (IconPick.restoreOriginalIcon(true)) showList();
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = dp(18);
        c.addView(cancel, clp);

        setContentView(root);
    }

    private void addStyleRow(LinearLayout parent, final wj w, boolean current) {
        if (w == null) return;
        LinearLayout row = card(current ? CORAL : 0xFFE9E9E9, current ? 2 : 1);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(12), dp(8), dp(12));
        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                detail = w;
                loadDetailList();
                showDetail();
            }
        });

        final ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(dp(7), dp(7), dp(7), dp(7));
        iv.setBackground(round(0xFFF7F7F7, 14, 0xFFECECEC, 1));
        row.addView(iv, new LinearLayout.LayoutParams(dp(56), dp(56)));
        loadIcon(w.a, iv, null);

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, -2, 1f);
        mlp.leftMargin = dp(12);
        row.addView(mid, mlp);

        String origin = originOf(w);
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        String nm = TextUtils.isEmpty(w.b) ? w.a : w.b;
        TextView name = text(nm, 16, TEXT, Typeface.BOLD);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        titleRow.addView(name);
        String ot = "official".equals(origin) ? "官方" : ("local".equals(origin) ? "自定义" : "社区");
        TextView otv = tag(ot, "official".equals(origin) ? CORAL : 0xFF666666, "official".equals(origin) ? CORAL_BG : TAG_BG);
        LinearLayout.LayoutParams otlp = new LinearLayout.LayoutParams(-2, -2);
        otlp.leftMargin = dp(6);
        titleRow.addView(otv, otlp);
        if (current) {
            TextView cur = text("当前选用", 11, CORAL, Typeface.BOLD);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
            clp.leftMargin = dp(6);
            titleRow.addView(cur, clp);
        }
        mid.addView(titleRow);

        TextView sid = text(w.a == null ? "" : w.a, 12, SUB, Typeface.NORMAL);
        sid.setSingleLine(true);
        sid.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = dp(5);
        mid.addView(sid, slp);

        TextView arrow = text("›", 22, 0xFFA0A0A0, Typeface.NORMAL);
        arrow.setGravity(Gravity.CENTER);
        row.addView(arrow, new LinearLayout.LayoutParams(dp(26), -2));

        parent.addView(row, matchWrap(10));
    }

    private void loadDetailList() {
        detailList = IconPick.matchList();
        if (detailList.isEmpty() && detail != null) {
            detailList = new ArrayList<wj>();
            detailList.add(detail);
        }
    }

    // ---------- 详情页（候选样式可原地切换） ----------

    private void showDetail() {
        final wj w0 = detail;
        if (w0 == null) { showList(); return; }
        WM app = IconPick.matchApp();
        label = IconPick.matchLabelText();
        if (TextUtils.isEmpty(label)) label = app != null ? app.c : "应用";
        if (detailList == null || detailList.isEmpty()) loadDetailList();
        clearDetailRefs();

        LinearLayout root = page("图标详情", "设为默认", new View.OnClickListener() {
            @Override public void onClick(View v) { applyCurrent(); }
        });
        LinearLayout c = content(root);

        // 大图卡片
        LinearLayout big = card(0xFFE6E3DF, 1);
        big.setOrientation(LinearLayout.VERTICAL);
        big.setGravity(Gravity.CENTER_HORIZONTAL);
        big.setPadding(dp(16), dp(20), dp(16), dp(14));

        dBigIcon = new ImageView(this);
        dBigIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        dBigIcon.setPadding(dp(10), dp(10), dp(10), dp(10));
        dBigIcon.setBackground(round(0xFFF7F6F4, 24, 0xFFE6E4E1, 1));
        big.addView(dBigIcon, new LinearLayout.LayoutParams(dp(132), dp(132)));

        dBadges = new LinearLayout(this);
        dBadges.setOrientation(LinearLayout.HORIZONTAL);
        dBadges.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.topMargin = dp(16);
        big.addView(dBadges, blp);
        c.addView(big, matchWrap(0));

        // 候选样式横列
        if (detailList.size() > 1) {
            LinearLayout varCard = card(0xFFE9E9E9, 1);
            varCard.setOrientation(LinearLayout.VERTICAL);
            varCard.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout vh = new LinearLayout(this);
            vh.setOrientation(LinearLayout.HORIZONTAL);
            vh.setGravity(Gravity.CENTER_VERTICAL);
            vh.addView(text("候选样式", 15, TEXT, Typeface.BOLD), new LinearLayout.LayoutParams(0, -2, 1f));
            vh.addView(text("共 " + detailList.size() + " 款样式", 12, SUB, Typeface.NORMAL));
            varCard.addView(vh, new LinearLayout.LayoutParams(-1, -2));

            HorizontalScrollView hsv = new HorizontalScrollView(this);
            hsv.setHorizontalScrollBarEnabled(false);
            hsv.setFillViewport(true);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(10), 0, 0);
            hsv.addView(row, new ViewGroup.LayoutParams(-2, -2));
            for (int i = 0; i < detailList.size(); i++) {
                final wj item = detailList.get(i);
                if (item == null) continue;
                LinearLayout box = new LinearLayout(this);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setGravity(Gravity.CENTER_HORIZONTAL);
                box.setPadding(dp(6), dp(6), dp(6), dp(6));
                box.setClickable(true);
                box.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (item != null) {
                            detail = item;
                            RunLog.log("Gallery", "详情页切换候选样式 id=" + item.a + " name=" + item.b);
                            refreshDetail();
                        }
                    }
                });
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iv.setPadding(dp(6), dp(6), dp(6), dp(6));
                iv.setBackground(round(0xFFF7F7F7, 12, 0xFFECECEC, 1));
                box.addView(iv, new LinearLayout.LayoutParams(dp(52), dp(52)));
                loadIcon(item.a, iv, null);
                String nm = TextUtils.isEmpty(item.b) ? item.a : item.b;
                TextView nt = text(nm, 11, TEXT, Typeface.NORMAL);
                nt.setSingleLine(true);
                nt.setEllipsize(TextUtils.TruncateAt.END);
                nt.setGravity(Gravity.CENTER);
                nt.setPadding(dp(2), dp(5), dp(2), 0);
                box.addView(nt, new LinearLayout.LayoutParams(dp(66), -2));
                LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(dp(78), -2);
                if (i > 0) blp2.leftMargin = dp(6);
                row.addView(box, blp2);
                variantBoxes.add(box);
                variantNames.add(nt);
                variantIds.add(item.a == null ? "" : item.a);
            }
            varCard.addView(hsv, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams vclp = new LinearLayout.LayoutParams(-1, -2);
            vclp.topMargin = dp(12);
            c.addView(varCard, vclp);
        }

        // 图标基础信息
        LinearLayout base = infoCard("图标基础信息");
        dBaseName = text("", 14, TEXT, Typeface.BOLD);
        addKvView(base, "图标名称", dBaseName);
        dBasePkg = text("", 13, 0xFF555555, Typeface.BOLD);
        dBasePkg.setMaxLines(3);
        dBasePkg.setEllipsize(TextUtils.TruncateAt.END);
        addKvView(base, "关联包名", dBasePkg);
        dSizeVal = text("加载中…", 14, TEXT, Typeface.BOLD);
        addKvView(base, "图标尺寸", dSizeVal);
        dBaseStatus = text("已发布", 14, 0xFF3C8C54, Typeface.BOLD);
        addKvView(base, "资源状态", dBaseStatus);
        LinearLayout.LayoutParams baselp = new LinearLayout.LayoutParams(-1, -2);
        baselp.topMargin = dp(14);
        c.addView(base, baselp);

        // 作者信息
        LinearLayout author = infoCard("作者信息");
        dAuthorCreator = text("", 14, TEXT, Typeface.BOLD);
        addKvView(author, "创作者", dAuthorCreator);
        dAuthorTime = text("", 14, TEXT, Typeface.BOLD);
        addKvView(author, "发布时间", dAuthorTime);
        LinearLayout.LayoutParams authlp = new LinearLayout.LayoutParams(-1, -2);
        authlp.topMargin = dp(14);
        c.addView(author, authlp);

        // 主按钮
        dUseBtn = new TextView(this);
        dUseBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        dUseBtn.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        dUseBtn.setTextColor(Color.WHITE);
        dUseBtn.setGravity(Gravity.CENTER);
        dUseBtn.setBackground(round(CORAL, 14, 0, 0));
        dUseBtn.setPadding(0, dp(15), 0, dp(15));
        dUseBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { applyCurrent(); }
        });
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(-1, -2);
        ulp.topMargin = dp(18);
        c.addView(dUseBtn, ulp);

        TextView restore = new TextView(this);
        restore.setText("恢复使用原图标（取消适配）");
        restore.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        restore.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        restore.setTextColor(TEXT);
        restore.setGravity(Gravity.CENTER);
        restore.setBackground(round(CARD, 14, 0xFFDDDAD5, 1));
        restore.setPadding(0, dp(14), 0, dp(14));
        restore.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (IconPick.restoreOriginalIcon(true)) {
                    detail = null;
                    clearDetailRefs();
                    showList();
                }
            }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.topMargin = dp(10);
        c.addView(restore, rlp);

        TextView note = text("点击「候选样式」可原地切换并查看对应图标信息；设为默认后，导出的图标包会使用该样式；随时可恢复原图标。", 12, SUB, Typeface.NORMAL);
        note.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = dp(10);
        nlp.leftMargin = dp(4);
        nlp.rightMargin = dp(4);
        c.addView(note, nlp);

        setContentView(root);
        refreshDetail();
    }

    private void applyCurrent() {
        if (detail == null) return;
        if (IconPick.applyMatchIcon(detail)) refreshDetail();
    }

    private void refreshDetail() {
        final wj w = detail;
        if (w == null || dBigIcon == null) return;
        final String id = w.a;
        dBaseName.setText(TextUtils.isEmpty(w.b) ? (id == null ? "" : id) : w.b);
        String pkgs = packagesOf(w);
        if (TextUtils.isEmpty(pkgs)) {
            WM app = IconPick.matchApp();
            pkgs = app != null ? app.a : "";
        }
        dBasePkg.setText(pkgs);
        dBaseStatus.setText("已发布");
        String origin = originOf(w);
        boolean official = "official".equals(origin);
        dAuthorCreator.setText(official ? "Smartisan 官方设计组" : ("local".equals(origin) ? "本地自定义" : "社区创作者"));
        dAuthorTime.setText(official ? "官方基线版本" : (TextUtils.isEmpty(w.l) ? "—" : w.l));

        // 大图与尺寸
        dSizeVal.setText("加载中…");
        dBigIcon.setImageDrawable(null);
        dBigIcon.setTag(id);
        loadIcon(id, dBigIcon, new SizeCb() {
            @Override public void onBitmap(Bitmap b) {
                if (b != null && dSizeVal != null && detail == w) {
                    dSizeVal.setText(b.getWidth() + " × " + b.getHeight() + " 像素");
                }
            }
        });

        // 标签
        dBadges.removeAllViews();
        String originTag = official ? "Smartisan 官方来源" : ("local".equals(origin) ? "本地自定义" : "社区投稿");
        dBadges.addView(tag(originTag, 0xFF666666, TAG_BG));
        TextView st = tag("已发布", 0xFF3C8C54, 0xFFEAF4EC);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(-2, -2);
        stlp.leftMargin = dp(6);
        dBadges.addView(st, stlp);
        if (IconPick.isMatchCurrent(w)) {
            TextView cur = tag("当前选用", CORAL, CORAL_BG);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
            clp.leftMargin = dp(6);
            dBadges.addView(cur, clp);
        }

        // 候选样式选中状态
        for (int i = 0; i < variantIds.size(); i++) {
            boolean selected = variantIds.get(i).equals(id);
            LinearLayout box = variantBoxes.get(i);
            TextView nt = variantNames.get(i);
            if (box != null) box.setBackground(round(selected ? 0xFFFFFFFF : 0xFFF7F7F7, 12, selected ? CORAL : 0xFFE6E6E6, selected ? 2 : 1));
            if (nt != null) {
                nt.setTextColor(selected ? CORAL : TEXT);
                nt.setTypeface(Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
            }
        }

        boolean isCur = IconPick.isMatchCurrent(w);
        if (dUseBtn != null) {
            dUseBtn.setText(isCur ? "已设为「" + label + "」图标" : "设为「" + label + "」图标");
            dUseBtn.setAlpha(isCur ? 0.65f : 1f);
        }
    }

    private String originOf(wj w) {
        try {
            String o = w.a();
            if (o != null) return o;
        } catch (Throwable t) { }
        return "official";
    }

    private String packagesOf(wj w) {
        try {
            if (w.d instanceof List) {
                List<?> list = (List<?>) w.d;
                StringBuilder sb = new StringBuilder();
                for (Object o : list) {
                    if (o == null) continue;
                    String s = String.valueOf(o);
                    if (s.length() == 0) continue;
                    if (sb.length() > 0) sb.append(", ");
                    sb.append(s);
                }
                return sb.toString();
            }
            if (w.d != null) return String.valueOf(w.d);
        } catch (Throwable t) { }
        return "";
    }

    // ---------- 控件工具 ----------

    private LinearLayout infoCard(String title) {
        LinearLayout box = card(0xFFE6E3DF, 1);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(14), dp(16), dp(6));
        TextView t = text(title, 15, TEXT, Typeface.BOLD);
        t.setPadding(0, 0, 0, dp(8));
        box.addView(t);
        return box;
    }

    private void addKvView(LinearLayout box, String k, TextView value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(9), 0, dp(9));
        TextView kt = text(k, 14, SUB, Typeface.NORMAL);
        row.addView(kt, new LinearLayout.LayoutParams(dp(92), -2));
        value.setGravity(Gravity.END);
        row.addView(value, new LinearLayout.LayoutParams(0, -2, 1f));
        View line = new View(this);
        line.setBackgroundColor(0xFFF0EEEC);
        box.addView(row);
        box.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
    }

    private LinearLayout card(int strokeColor, int strokeWidth) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setBackground(round(CARD, 16, strokeColor, strokeWidth));
        try { v.setElevation(dp(strokeWidth > 0 ? 1 : 0)); } catch (Throwable t) { }
        return v;
    }

    private GradientDrawable round(int fill, float radiusDp, int strokeColor, float strokeWidthDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (strokeWidthDp > 0) g.setStroke(dp(strokeWidthDp), strokeColor);
        return g;
    }

    private TextView tag(String s, int color, int bg) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setTextColor(color);
        t.setBackground(round(bg, 8, 0, 0));
        t.setPadding(dp(7), dp(2), dp(7), dp(2));
        return t;
    }

    private TextView text(String s, float sp, int color, int style) {
        TextView t = new TextView(this);
        t.setText(s == null ? "" : s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.DEFAULT, style);
        return t;
    }

    private LinearLayout.LayoutParams matchWrap(int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(bottom);
        return lp;
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    // ---------- 图标加载（磁盘缓存 + 多镜像并发竞速） ----------

    private static String sanitize(String s) {
        if (s == null) return "";
        return s.replaceAll("[^A-Za-z0-9._~@-]", "_");
    }

    private void loadIcon(final String sourceId, final ImageView iv, final SizeCb cb) {
        if (iv == null) return;
        iv.setTag(sourceId);
        if (TextUtils.isEmpty(sourceId)) return;
        Bitmap hit = MEM.get(sourceId);
        if (hit != null) {
            iv.setImageBitmap(hit);
            if (cb != null) cb.onBitmap(hit);
            return;
        }
        final Context ctx = getApplicationContext();
        final long t0 = SystemClock.elapsedRealtime();
        EXEC.execute(new Runnable() {
            @Override public void run() {
                Bitmap bm = null;
                String from = "cache";
                try {
                    File dir = new File(ctx.getFilesDir(), "online_icons_v2");
                    File cached = new File(dir, sanitize(sourceId) + ".img");
                    if (!cached.isFile()) {
                        File legacy = new File(dir, sanitize(sourceId + "@0@original") + ".img");
                        if (legacy.isFile()) cached = legacy;
                    }
                    if (cached.isFile()) {
                        try { bm = BitmapFactory.decodeFile(cached.getAbsolutePath()); } catch (Throwable t) { bm = null; }
                    }
                    if (bm == null) {
                        byte[] data = fetchRacing(sourceId);
                        if (data != null) {
                            try { bm = BitmapFactory.decodeByteArray(data, 0, data.length); } catch (Throwable t) { bm = null; }
                            try {
                                if (bm != null) {
                                    if (!dir.isDirectory()) dir.mkdirs();
                                    File outFile = new File(dir, sanitize(sourceId) + ".img");
                                    FileOutputStream fos = new FileOutputStream(outFile);
                                    try { fos.write(data); fos.flush(); } finally { fos.close(); }
                                    cached = outFile;
                                }
                            } catch (Throwable t) { }
                            from = "network";
                        }
                    }
                } catch (Throwable t) {
                    RunLog.logThrowable("IconLoad", t);
                }
                final Bitmap fb = bm;
                final String ffrom = from;
                long cost = SystemClock.elapsedRealtime() - t0;
                if (fb != null) {
                    MEM.put(sourceId, fb);
                    RunLog.log("IconLoad", "成功 id=" + sourceId + " via=" + ffrom + " cost=" + cost + "ms size=" + fb.getWidth() + "x" + fb.getHeight());
                } else {
                    RunLog.log("IconLoad", "失败 id=" + sourceId + " cost=" + cost + "ms（全部镜像不可用）");
                }
                MAIN.post(new Runnable() {
                    @Override public void run() {
                        if (fb != null && sourceId.equals(iv.getTag())) {
                            iv.setImageBitmap(fb);
                            if (cb != null) cb.onBitmap(fb);
                        }
                    }
                });
            }
        });
    }

    /** 并发尝试前 4 个镜像，取最快成功的；失败后再顺序尝试剩余镜像。 */
    private static byte[] fetchRacing(String sourceId) {
        int n = RAW_BASES.length;
        final String[] urls = new String[n];
        int start = preferred % n;
        for (int i = 0; i < n; i++) {
            int idx = (start + i) % n;
            urls[i] = RAW_BASES[idx] + sourceId + ".png";
        }
        ExecutorCompletionService<FetchRes> ecs = new ExecutorCompletionService<FetchRes>(FETCH);
        List<Future<FetchRes>> futures = new ArrayList<Future<FetchRes>>();
        int parallel = Math.min(4, n);
        for (int i = 0; i < parallel; i++) {
            final int idx = i;
            futures.add(ecs.submit(new Callable<FetchRes>() {
                @Override public FetchRes call() {
                    byte[] b = fetch(urls[idx]);
                    return b != null ? new FetchRes(idx, b) : null;
                }
            }));
        }
        byte[] result = null;
        int winner = -1;
        long deadline = SystemClock.elapsedRealtime() + 9000;
        int remaining = parallel;
        while (remaining > 0) {
            long left = deadline - SystemClock.elapsedRealtime();
            if (left <= 0) break;
            try {
                Future<FetchRes> f = ecs.poll(left, TimeUnit.MILLISECONDS);
                if (f == null) break;
                remaining--;
                FetchRes r = f.get();
                if (r != null && r.data != null) {
                    result = r.data;
                    winner = r.idx;
                    break;
                }
            } catch (Throwable t) {
                remaining--;
            }
        }
        for (Future<FetchRes> f : futures) {
            try { f.cancel(true); } catch (Throwable t) { }
        }
        if (result == null) {
            for (int i = parallel; i < n; i++) {
                byte[] b = fetch(urls[i]);
                if (b != null) {
                    result = b;
                    winner = i;
                    break;
                }
            }
        }
        if (winner >= 0) preferred = (start + winner) % n;
        return result;
    }

    private static byte[] fetch(String url) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(4000);
            c.setReadTimeout(6000);
            c.setInstanceFollowRedirects(true);
            c.setUseCaches(false);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 SmartisanIconHub/1.2.24");
            c.setRequestProperty("Accept", "image/png,image/*;q=0.8,*/*;q=0.5");
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) return null;
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int k;
            int total = 0;
            while ((k = in.read(buf)) > 0) {
                total += k;
                if (total > 3 * 1024 * 1024) break;
                bos.write(buf, 0, k);
            }
            try { in.close(); } catch (Throwable t) { }
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        } finally {
            try { if (c != null) c.disconnect(); } catch (Throwable t) { }
        }
    }

    private static Bitmap drawableToBitmap(Drawable d, int size) {
        try {
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas cv = new android.graphics.Canvas(bmp);
            d.setBounds(0, 0, size, size);
            d.draw(cv);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }
}
