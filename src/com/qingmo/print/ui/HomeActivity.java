package com.qingmo.print.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.qingmo.print.R;
import com.qingmo.print.core.Doc;
import com.qingmo.print.core.DocStore;
import com.qingmo.print.core.Importer;
import com.qingmo.print.core.PrinterConfig;
import com.qingmo.print.core.PrinterStatus;
import com.qingmo.print.core.UsbPrinter;
import com.qingmo.print.util.Ui;

import java.util.List;

public class HomeActivity extends Activity {

    private static final int REQ_PICK = 21;

    private DocStore store;
    private PrinterConfig cfg;
    private LinearLayout recentBox;
    private TextView printerTitle;
    private TextView printerSub;
    private View printerDot;
    private String pendingMime;
    private TextView printerDetail;
    private Handler ticker;
    private boolean probing;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new DocStore(this);
        cfg = PrinterConfig.load(this);
        Ui.statusBar(this, Ui.BG, true);
        setContentView(build());
    }

    @Override
    protected void onResume() {
        super.onResume();
        cfg = PrinterConfig.load(this);
        refreshPrinter();
        refreshRecent();
        startTicker();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopTicker();
    }

    private View build() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = Ui.col(this);
        col.setPadding(0, 0, 0, Ui.dp(this, 96));
        sv.addView(col);
        root.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // ---------- 顶部 ----------
        LinearLayout head = Ui.row(this);
        head.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 4));
        LinearLayout headText = Ui.col(this);
        headText.addView(Ui.text(this, "轻墨打印", 25, Ui.INK, true));
        TextView sub = Ui.text(this, "Word · PDF · 图片 · 手机里就能改", 12.5f, Ui.INK3, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 3);
        headText.addView(sub, slp);
        head.addView(headText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView set = Ui.icon(this, R.drawable.ic_setting, 21, Ui.INK2);
        FrameLayout setBadge = new FrameLayout(this);
        setBadge.setBackground(Ui.round(this, 0xFFEDEFF4, 22));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(Ui.dp(this, 21), Ui.dp(this, 21));
        ilp.gravity = Gravity.CENTER;
        setBadge.addView(set, ilp);
        setBadge.setOnClickListener(v -> startActivity(new Intent(this, PrinterSetupActivity.class)));
        Ui.pressable(this, setBadge, 0x22000000);
        head.addView(setBadge, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        col.addView(head);

        // ---------- 打印机状态卡 ----------
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.gradient(this, 0xFF2C5CE6, 0xFF12327F, 26));
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 20), 0);
        card.setLayoutParams(clp);
        card.setOnClickListener(v -> startActivity(new Intent(this, PrinterSetupActivity.class)));

        FrameLayout iconWrap = new FrameLayout(this);
        iconWrap.setBackground(Ui.round(this, 0x33FFFFFF, 16));
        ImageView pIcon = Ui.icon(this, R.drawable.ic_print, 24, 0xFFFFFFFF);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24));
        plp.gravity = Gravity.CENTER;
        iconWrap.addView(pIcon, plp);
        card.addView(iconWrap, new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52)));

        LinearLayout mid = Ui.col(this);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.leftMargin = Ui.dp(this, 14);
        card.addView(mid, mlp);
        printerTitle = Ui.text(this, "未连接打印机", 16.5f, 0xFFFFFFFF, true);
        mid.addView(printerTitle);
        LinearLayout statusRow = Ui.row(this);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = Ui.dp(this, 5);
        mid.addView(statusRow, stlp);
        printerDot = new View(this);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dp(this, 6), Ui.dp(this, 6));
        dlp.rightMargin = Ui.dp(this, 6);
        printerDot.setLayoutParams(dlp);
        printerDot.setBackground(Ui.round(this, 0xFF9AA0AC, 3));
        statusRow.addView(printerDot);
        printerSub = Ui.text(this, "点这里去连接", 12, 0xCCFFFFFF, false);
        statusRow.addView(printerSub);

        printerDetail = Ui.text(this, "", 11.5f, 0x99FFFFFF, false);
        printerDetail.setMaxLines(2);
        LinearLayout.LayoutParams pdlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pdlp.topMargin = Ui.dp(this, 6);
        mid.addView(printerDetail, pdlp);

        TextView manage = Ui.text(this, "管理", 13, 0xFF1F4FD8, true);
        manage.setGravity(Gravity.CENTER);
        manage.setBackground(Ui.round(this, 0xFFFFFFFF, 18));
        LinearLayout.LayoutParams mglp = new LinearLayout.LayoutParams(Ui.dp(this, 62), Ui.dp(this, 36));
        card.addView(manage, mglp);
        col.addView(card);

        // ---------- 开始打印 ----------
        LinearLayout sec1 = Ui.row(this);
        sec1.setPadding(Ui.dp(this, 20), Ui.dp(this, 26), Ui.dp(this, 20), Ui.dp(this, 10));
        sec1.addView(Ui.section(this, "开始打印"));
        col.addView(sec1);

        LinearLayout grid = Ui.col(this);
        grid.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 20), 0);
        LinearLayout r1 = Ui.row(this);
        r1.addView(tile("Word 文档", "docx 直接打", R.drawable.ic_doc, 0xFFE8EFFD, 0xFF2C5CE6,
                () -> pick("application/vnd.openxmlformats-officedocument.wordprocessingml.document")),
                weightLp(0, 0, 8));
        r1.addView(tile("PDF 文件", "原样输出", R.drawable.ic_pdf, 0xFFFCE9E9, 0xFFD94841,
                () -> pick("application/pdf")), weightLp(8, 0, 0));
        grid.addView(r1);
        LinearLayout r2 = Ui.row(this);
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2lp.topMargin = Ui.dp(this, 12);
        grid.addView(r2, r2lp);
        r2.addView(tile("图片", "相册里的图", R.drawable.ic_img, 0xFFE9F6EE, 0xFF1E9E52,
                () -> pick("image/*")), weightLp(0, 0, 8));
        r2.addView(tile("新建文档", "手机上写完直接打", R.drawable.ic_edit, 0xFFFDF1E3, 0xFFCE7B22,
                () -> startActivity(new Intent(this, EditorActivity.class))), weightLp(8, 0, 0));
        col.addView(grid);

        // ---------- 最近 ----------
        LinearLayout sec2 = Ui.row(this);
        sec2.setPadding(Ui.dp(this, 20), Ui.dp(this, 26), Ui.dp(this, 20), Ui.dp(this, 10));
        sec2.addView(Ui.section(this, "最近"));
        View spacer = new View(this);
        sec2.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        TextView all = Ui.text(this, "全部", 13, Ui.PRIMARY, true);
        all.setOnClickListener(v -> startActivity(new Intent(this, DocListActivity.class)));
        sec2.addView(all);
        col.addView(sec2);

        recentBox = Ui.col(this);
        recentBox.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 20), 0);
        col.addView(recentBox);

        // ---------- 支持一下 ----------
        col.addView(donateCard());

        // ---------- 版本行 ----------
        TextView verText = Ui.text(this, versionLine(), 11, Ui.INK3, false);
        verText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = Ui.dp(this, 16);
        vlp.bottomMargin = Ui.dp(this, 8);
        col.addView(verText, vlp);

        // ---------- 底部导航 ----------
        root.addView(bottomNav(), bottomLp());
        return root;
    }

    /** 自愿打赏入口：不买也能用全部功能，所以放最底下，说清楚是自愿 */
    private View donateCard() {
        LinearLayout box = Ui.row(this);
        box.setBackground(Ui.round(this, 0xFFFFFFFF, 18));
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(this, 20), Ui.dp(this, 22), Ui.dp(this, 20), 0);
        box.setLayoutParams(lp);

        LinearLayout left = Ui.col(this);
        left.addView(Ui.text(this, "这软件帮你把纸打出来了？", 14.5f, Ui.INK, true));
        left.addView(Ui.gap(this, 4));
        left.addView(Ui.text(this, "打不打赏都能用，所有功能一个不少。愿意请我喝杯咖啡就点右边。", 11.5f, Ui.INK3, false));
        box.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView go = Ui.text(this, "支持一下", 13, 0xFF1F4FD8, true);
        go.setGravity(Gravity.CENTER);
        go.setBackground(Ui.round(this, 0xFFEDF1FE, 18));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(Ui.dp(this, 82), Ui.dp(this, 36));
        glp.leftMargin = Ui.dp(this, 10);
        box.addView(go, glp);

        box.setOnClickListener(v -> showDonate());
        Ui.pressable(this, box, 0x14000000);
        return box;
    }

    private void showDonate() {
        LinearLayout c = Ui.col(this);
        int pad = Ui.dp(this, 22);
        c.setPadding(pad, Ui.dp(this, 20), pad, Ui.dp(this, 6));
        c.setBackgroundColor(0xFFFFFFFF);

        TextView t = Ui.text(this, "请我喝杯咖啡", 17, Ui.INK, true);
        t.setGravity(Gravity.CENTER);
        c.addView(t);
        c.addView(Ui.gap(this, 6));
        TextView s = Ui.text(this, "纯自愿，不再解锁任何东西——功能本来就全给了。", 12f, Ui.INK3, false);
        s.setGravity(Gravity.CENTER);
        c.addView(s);
        c.addView(Ui.gap(this, 14));

        ImageView qr = new ImageView(this);
        qr.setImageResource(R.drawable.donate_qr);
        qr.setAdjustViewBounds(true);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                Ui.dp(this, 232), Ui.dp(this, 232));
        qlp.gravity = Gravity.CENTER_HORIZONTAL;
        c.addView(qr, qlp);
        c.addView(Ui.gap(this, 12));

        TextView tip = Ui.text(this, "微信「扫一扫」扫这张码就行。\n一分不给也照用，别有心理负担。", 11.5f, Ui.INK3, false);
        tip.setGravity(Gravity.CENTER);
        c.addView(tip);

        new AlertDialog.Builder(this)
                .setView(c)
                .setPositiveButton("关闭", null)
                .show();
    }

    /** 页脚版本行：版本号从安装包读，不在代码里写死，省得改版本忘了改字 */
    private String versionLine() {
        String v = "";
        try {
            android.content.pm.PackageInfo pi =
                    getPackageManager().getPackageInfo(getPackageName(), 0);
            v = pi.versionName == null ? "" : pi.versionName;
        } catch (Exception ignored) {
        }
        return (v.isEmpty() ? "" : "v" + v + "  ·  ") + "全功能免费 · 开源 MIT";
    }

    private LinearLayout.LayoutParams weightLp(int left, int top, int right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, left), Ui.dp(this, top), Ui.dp(this, right), 0);
        return lp;
    }

    private View tile(String title, String sub, int iconRes, int badgeColor, int tint, Runnable onClick) {
        LinearLayout box = Ui.col(this);
        box.setBackground(Ui.round(this, Ui.CARD, 20));
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 14));
        box.setMinimumHeight(Ui.dp(this, 112));
        box.addView(Ui.iconBadge(this, iconRes, 42, badgeColor, 21, tint));
        box.addView(Ui.gap(this, 12));
        box.addView(Ui.text(this, title, 15, Ui.INK, true));
        box.addView(Ui.gap(this, 3));
        box.addView(Ui.text(this, sub, 11.5f, Ui.INK3, false));
        box.setOnClickListener(v -> onClick.run());
        Ui.pressable(this, box, 0x14000000);
        return box;
    }

    private void refreshPrinter() {
        if (PrinterConfig.MODE_BROTHER_USB.equals(cfg.mode)) {
            List<UsbPrinter.Device> devs = UsbPrinter.list(this);
            UsbPrinter.Device found = null;
            for (UsbPrinter.Device d : devs) {
                if (d.isPrinterClass || d.dev.getVendorId() == 0x17ef) { found = d; break; }
            }
            if (found != null) {
                String name = found.dev.getProductName();
                if (name == null || name.trim().isEmpty()) name = "USB 打印机";
                printerTitle.setText(name.length() > 26 ? name.substring(0, 26) : name);
                printerSub.setText("USB OTG 已识别 · " + UsbPrinter.vendorName(found.dev.getVendorId()));
                printerDot.setBackground(Ui.round(this, Ui.OK, 3));
                if (printerDetail != null) printerDetail.setText("OTG 直连 · 状态看打印机面板");
            } else if (!cfg.usbTitle.isEmpty()) {
                printerTitle.setText(cfg.usbTitle);
                printerSub.setText("上次记录 · 现在没插上");
                printerDot.setBackground(Ui.round(this, Ui.WARN, 3));
                if (printerDetail != null) printerDetail.setText("插上 OTG 线就能打");
            } else {
                printerTitle.setText("未连接打印机");
                printerSub.setText("点这里去连接");
                printerDot.setBackground(Ui.round(this, 0xFF9AA0AC, 3));
                if (printerDetail != null) printerDetail.setText("");
            }
            return;
        }
        printerTitle.setText(channelName());
        printerSub.setText("正在检测…");
        printerDot.setBackground(Ui.round(this, 0xFF9AA0AC, 3));
        if (printerDetail != null) printerDetail.setText("");
        probeAsync();
    }

    private String channelName() {
        if (PrinterConfig.MODE_CUPS.equals(cfg.mode)
                || PrinterConfig.MODE_BROTHER_CUPS.equals(cfg.mode)) return "NAS · " + cfg.cupsQueue;
        if (PrinterConfig.MODE_BROTHER_NET.equals(cfg.mode)) return "直连 · " + cfg.netHost;
        return "系统打印";
    }

    private final Runnable tick = new Runnable() {
        public void run() {
            probeAsync();
            if (ticker != null) ticker.postDelayed(this, 6000);
        }
    };

    private void startTicker() {
        stopTicker();
        if (PrinterConfig.MODE_BROTHER_USB.equals(cfg.mode)) return;
        ticker = new Handler(Looper.getMainLooper());
        ticker.postDelayed(tick, 6000);
    }

    private void stopTicker() {
        if (ticker != null) {
            ticker.removeCallbacksAndMessages(null);
            ticker = null;
        }
    }

    private void probeAsync() {
        if (probing) return;
        probing = true;
        final PrinterConfig c = PrinterConfig.load(this);
        new Thread(() -> {
            final PrinterStatus st = PrinterStatus.probe(c, 3000);
            runOnUiThread(() -> {
                probing = false;
                applyStatus(st);
            });
        }).start();
    }

    private void applyStatus(PrinterStatus st) {
        if (isFinishing() || printerTitle == null) return;
        printerTitle.setText(channelName());
        printerSub.setText(st.headline());
        printerDot.setBackground(Ui.round(this, dotColor(st.level()), 3));
        if (printerDetail != null) printerDetail.setText(st.detail());
    }

    private int dotColor(int level) {
        if (level == 2) return 0xFFF87171;
        if (level == 1) return 0xFFFACC15;
        return 0xFF4ADE80;
    }

    private void refreshRecent() {
        recentBox.removeAllViews();
        List<Doc> list = store.list();
        if (list.isEmpty()) {
            LinearLayout empty = Ui.col(this);
            empty.setBackground(Ui.round(this, Ui.CARD, 18));
            empty.setPadding(Ui.dp(this, 18), Ui.dp(this, 22), Ui.dp(this, 18), Ui.dp(this, 22));
            empty.addView(Ui.text(this, "还没有文档", 14, Ui.INK2, true));
            empty.addView(Ui.gap(this, 4));
            empty.addView(Ui.text(this, "微信里长按文件 → 其他应用打开 → 选“轻墨打印”", 12, Ui.INK3, false));
            recentBox.addView(empty);
            return;
        }
        int n = Math.min(3, list.size());
        for (int i = 0; i < n; i++) {
            final Doc d = list.get(i);
            LinearLayout row = Ui.row(this);
            row.setBackground(Ui.round(this, Ui.CARD, 18));
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.topMargin = Ui.dp(this, 10);
            row.setLayoutParams(lp);

            int icon = "pdf".equals(d.kind) ? R.drawable.ic_pdf
                    : "image".equals(d.kind) ? R.drawable.ic_img : R.drawable.ic_doc;
            int color = "pdf".equals(d.kind) ? 0xFFFCE9E9
                    : "image".equals(d.kind) ? 0xFFE9F6EE : 0xFFE8EFFD;
            int tint = "pdf".equals(d.kind) ? 0xFFD94841
                    : "image".equals(d.kind) ? 0xFF1E9E52 : 0xFF2C5CE6;
            row.addView(Ui.iconBadge(this, icon, 40, color, 20, tint));
            LinearLayout mid = Ui.col(this);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            mlp.leftMargin = Ui.dp(this, 12);
            row.addView(mid, mlp);
            TextView t = Ui.text(this, d.title, 14, Ui.INK, true);
            t.setMaxLines(1);
            t.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            mid.addView(t);
            mid.addView(Ui.text(this, when(d.updated) + " · " + kindName(d.kind), 11.5f, Ui.INK3, false));
            row.setOnClickListener(v -> open(d));
            Ui.pressable(this, row, 0x14000000);
            recentBox.addView(row);
        }
    }

    private String kindName(String k) {
        if ("pdf".equals(k)) return "PDF";
        if ("image".equals(k)) return "图片";
        if ("word".equals(k)) return "Word";
        return "文本";
    }

    private String when(long t) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        java.util.Calendar o = java.util.Calendar.getInstance();
        o.setTimeInMillis(t);
        String hm = String.format("%02d:%02d", o.get(java.util.Calendar.HOUR_OF_DAY),
                o.get(java.util.Calendar.MINUTE));
        if (c.get(java.util.Calendar.YEAR) == o.get(java.util.Calendar.YEAR)
                && c.get(java.util.Calendar.DAY_OF_YEAR) == o.get(java.util.Calendar.DAY_OF_YEAR)) {
            return "今天 " + hm;
        }
        return (o.get(java.util.Calendar.MONTH) + 1) + "月" + o.get(java.util.Calendar.DAY_OF_MONTH) + "日";
    }

    private void open(Doc d) {
        Intent i = new Intent(this, PreviewActivity.class);
        i.putExtra("docId", d.id);
        startActivity(i);
    }

    private void pick(String mime) {
        pendingMime = mime;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mime);
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, false);
        try {
            startActivityForResult(i, REQ_PICK);
        } catch (Exception e) {
            Ui.toast(this, "这台手机上找不到文件选择器");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK && res == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            Doc d = Importer.importUri(this, uri, null, pendingMime);
            if (d == null) { Ui.toast(this, "读取失败，换个方式再试"); return; }
            store.save(d);
            open(d);
        }
    }

    private View bottomNav() {
        LinearLayout nav = Ui.row(this);
        nav.setBackgroundColor(0xFFFFFFFF);
        nav.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 8));
        nav.setElevation(Ui.dp(this, 12));
        nav.addView(navItem("首页", R.drawable.ic_home, true, null));
        nav.addView(navItem("文档", R.drawable.ic_folder, false,
                () -> startActivity(new Intent(this, DocListActivity.class))));
        nav.addView(navItem("打印机", R.drawable.ic_print, false,
                () -> startActivity(new Intent(this, PrinterSetupActivity.class))));
        return nav;
    }

    private View navItem(String label, int icon, boolean active, Runnable click) {
        LinearLayout item = Ui.col(this);
        item.setGravity(Gravity.CENTER);
        item.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        ImageView iv = Ui.icon(this, icon, 22, active ? Ui.PRIMARY : Ui.INK3);
        item.addView(iv);
        TextView t = Ui.text(this, label, 10.5f, active ? Ui.PRIMARY : Ui.INK3, active);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 2);
        item.addView(t, lp);
        if (click != null) item.setOnClickListener(v -> click.run());
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        item.setLayoutParams(wlp);
        return item;
    }

    private FrameLayout.LayoutParams bottomLp() {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM;
        return lp;
    }
}
