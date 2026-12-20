package com.qingmo.print.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.qingmo.print.R;
import com.qingmo.print.core.CupsPrinter;
import com.qingmo.print.core.Doc;
import com.qingmo.print.core.DocStore;
import com.qingmo.print.core.PrinterConfig;
import com.qingmo.print.core.PrinterModels;
import com.qingmo.print.core.PrinterStatus;
import com.qingmo.print.core.UsbPrinter;
import com.qingmo.print.util.Ui;

import java.util.List;

public class PrinterSetupActivity extends Activity {

    private PrinterConfig cfg;
    private LinearLayout modeRow;
    private EditText hostInput, portInput, queueInput;
    private EditText netHostInput, netPortInput;
    private LinearLayout usbBox;
    private LinearLayout dpiRow;
    private LinearLayout modelBox;

    private TextView stTitle, stDetail, stReason, stTime;
    private View stDot;
    private Handler ticker;
    private boolean probing;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        cfg = PrinterConfig.load(this);
        Ui.statusBar(this, Ui.BG, true);
        setContentView(build());
    }

    @Override
    protected void onResume() {
        super.onResume();
        cfg = PrinterConfig.load(this);
        refreshStatus();
        startTicker();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopTicker();
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topBar(this, "打印机设置", null, this::finish));

        ScrollView sv = new ScrollView(this);
        LinearLayout col = Ui.col(this);
        col.setPadding(Ui.dp(this, 18), Ui.dp(this, 4), Ui.dp(this, 18), Ui.dp(this, 30));
        sv.addView(col);
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ---- 当前状态（实时） ----
        col.addView(sectionLabel("当前打印机状态"));
        LinearLayout stCard = Ui.col(this);
        stCard.setBackground(Ui.round(this, Ui.CARD, 18));
        stCard.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        LinearLayout.LayoutParams stclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stclp.topMargin = Ui.dp(this, 8);
        col.addView(stCard, stclp);

        LinearLayout stTop = Ui.row(this);
        stDot = new View(this);
        LinearLayout.LayoutParams sdlp = new LinearLayout.LayoutParams(Ui.dp(this, 9), Ui.dp(this, 9));
        sdlp.rightMargin = Ui.dp(this, 8);
        stDot.setLayoutParams(sdlp);
        stDot.setBackground(Ui.round(this, 0xFF9AA0AC, 5));
        stTop.addView(stDot);
        stTitle = Ui.text(this, "检测中…", 17, Ui.INK, true);
        stTop.addView(stTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView stFresh = Ui.text(this, "刷新", 12.5f, Ui.PRIMARY, true);
        stFresh.setGravity(Gravity.CENTER);
        stFresh.setBackground(Ui.round(this, 0xFFE8EFFD, 14));
        stFresh.setOnClickListener(v -> refreshStatus());
        stTop.addView(stFresh, new LinearLayout.LayoutParams(Ui.dp(this, 58), Ui.dp(this, 30)));
        stCard.addView(stTop);

        stDetail = Ui.text(this, "", 12.5f, Ui.INK2, false);
        LinearLayout.LayoutParams ddlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ddlp.topMargin = Ui.dp(this, 7);
        stCard.addView(stDetail, ddlp);

        stReason = Ui.text(this, "", 12, Ui.WARN, false);
        LinearLayout.LayoutParams rrlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rrlp.topMargin = Ui.dp(this, 5);
        stCard.addView(stReason, rrlp);

        stTime = Ui.text(this, "", 11, Ui.INK3, false);
        LinearLayout.LayoutParams ttlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ttlp.topMargin = Ui.dp(this, 4);
        stCard.addView(stTime, ttlp);

        // ---- 机型 ----
        col.addView(sectionLabel("机型（吃这套光栅流的机器）"));
        modelBox = Ui.col(this);
        modelBox.setBackground(Ui.round(this, Ui.CARD, 18));
        modelBox.setPadding(Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
        LinearLayout.LayoutParams mblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mblp.topMargin = Ui.dp(this, 8);
        col.addView(modelBox, mblp);
        refreshModelRow();

        // ---- 常用预设 ----
        col.addView(sectionLabel("常用预设（点一下就配好）"));
        LinearLayout presetBox = Ui.col(this);
        presetBox.setBackground(Ui.round(this, Ui.CARD, 18));
        presetBox.setPadding(Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
        LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pblp.topMargin = Ui.dp(this, 8);
        col.addView(presetBox, pblp);

        presetBox.addView(presetRow("家里 · 联想 M7216NWA（走 NAS）",
                "192.168.1.101 : 631 · 队列 M7216NWA · IPP/PDF",
                new Runnable() {
                    public void run() {
                        if (hostInput == null) return;
                        hostInput.setText("192.168.1.101");
                        portInput.setText("631");
                        queueInput.setText("M7216NWA");
                        collect();
                        cfg.mode = PrinterConfig.MODE_CUPS;
                        cfg.modelId = "lenovo_m7216nwa";
                        cfg.brotherDpi = 600;
                        cfg.save(PrinterSetupActivity.this);
                        refreshModes();
                        refreshModelRow();
                        Ui.toast(PrinterSetupActivity.this, "已切到家里 NAS 打印，点测试页验证");
                    }
                }));
        presetBox.addView(divider());
        presetBox.addView(presetRow("家里 · M7216NWA（走 NAS · 直通出纸）推荐",
                "192.168.1.101 : 631 · 队列 M7216NWA_raw · 光栅原样转发",
                new Runnable() {
                    public void run() {
                        if (hostInput == null) return;
                        hostInput.setText("192.168.1.101");
                        portInput.setText("631");
                        queueInput.setText("M7216NWA_raw");
                        collect();
                        cfg.mode = PrinterConfig.MODE_BROTHER_CUPS;
                        cfg.modelId = "lenovo_m7216nwa";
                        cfg.brotherDpi = 600;
                        cfg.save(PrinterSetupActivity.this);
                        refreshModes();
                        refreshModelRow();
                        Ui.toast(PrinterSetupActivity.this, "已切到 NAS 直通，NAS 只转发不转码");
                    }
                }));
        presetBox.addView(divider());
        presetBox.addView(presetRow("家里 · M7216NWA 直连",
                "192.168.1.102 : 9100 · 光栅直发，不经过 NAS",
                new Runnable() {
                    public void run() {
                        if (netHostInput == null) return;
                        netHostInput.setText("192.168.1.102");
                        netPortInput.setText("9100");
                        collect();
                        cfg.mode = PrinterConfig.MODE_BROTHER_NET;
                        cfg.modelId = "lenovo_m7216nwa";
                        cfg.brotherDpi = 600;
                        cfg.save(PrinterSetupActivity.this);
                        refreshModes();
                        refreshModelRow();
                        Ui.toast(PrinterSetupActivity.this, "已切到打印机直连 9100");
                    }
                }));
        presetBox.addView(divider());
        presetBox.addView(presetRow("店里 · M7605D 插线",
                "USB / OTG 直连 · 内置兄弟光栅编码器",
                new Runnable() {
                    public void run() {
                        cfg.mode = PrinterConfig.MODE_BROTHER_USB;
                        cfg.modelId = "lenovo_m7605d";
                        cfg.brotherDpi = 600;
                        cfg.save(PrinterSetupActivity.this);
                        refreshModes();
                        refreshModelRow();
                        Ui.toast(PrinterSetupActivity.this, "已切到 USB 直连，插上 OTG 线就能打");
                    }
                }));

        // ---- 输出方式 ----
        col.addView(sectionLabel("输出方式"));
        android.widget.HorizontalScrollView mhs = new android.widget.HorizontalScrollView(this);
        mhs.setHorizontalScrollBarEnabled(false);
        modeRow = Ui.row(this);
        modeRow.setPadding(0, Ui.dp(this, 8), Ui.dp(this, 6), 0);
        mhs.addView(modeRow);
        col.addView(mhs);
        refreshModes();

        TextView testPage = Ui.button(this, "先打一张测试页，验证通道", 0xFFE8EFFD, 0xFF1F4FD8, 14, 46);
        LinearLayout.LayoutParams tplp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46));
        tplp.topMargin = Ui.dp(this, 12);
        col.addView(testPage, tplp);
        testPage.setOnClickListener(v -> printTestPage());

        // ---- 路由器转发 ----
        col.addView(sectionLabel("路由器转发（raw 9100）"));
        LinearLayout netCard = Ui.col(this);
        netCard.setBackground(Ui.round(this, Ui.CARD, 18));
        netCard.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 16));
        LinearLayout.LayoutParams nlp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp2.topMargin = Ui.dp(this, 8);
        col.addView(netCard, nlp2);

        netCard.addView(hint("路由器 IP（打印机 USB 插在路由器上）"));
        netHostInput = input(cfg.netHost, InputType.TYPE_CLASS_TEXT);
        netCard.addView(netHostInput, lpTop(6));

        scanResultBox = Ui.col(this);
        netCard.addView(scanResultBox);

        TextView scanBtn = Ui.button(this, "自动扫描局域网打印服务", 0xFFE8EFFD, 0xFF1F4FD8, 12, 44);
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        sblp.topMargin = Ui.dp(this, 10);
        netCard.addView(scanBtn, sblp);
        scanBtn.setOnClickListener(v -> scanLan(scanBtn));

        netCard.addView(hint("端口（一般是 9100）"));
        netPortInput = input(String.valueOf(cfg.netPort), InputType.TYPE_CLASS_NUMBER);
        netCard.addView(netPortInput, lpTop(6));

        TextView netSave = Ui.button(this, "保存", Ui.PRIMARY, 0xFFFFFFFF, 12, 44);
        LinearLayout.LayoutParams nslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        nslp.topMargin = Ui.dp(this, 14);
        netCard.addView(netSave, nslp);
        netSave.setOnClickListener(v -> {
            collect();
            cfg.mode = PrinterConfig.MODE_BROTHER_NET;
            cfg.save(this);
            Ui.toast(this, "已保存，模式：路由器转发");
            refreshModes();
        });

        // ---- 局域网 ----
        col.addView(sectionLabel("局域网 CUPS（NAS / 电脑）"));
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.round(this, Ui.CARD, 18));
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 16));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 8);
        col.addView(card, clp);

        card.addView(hint("CUPS 主机地址（NAS 或旧电脑的 IP）"));
        hostInput = input(cfg.cupsHost, InputType.TYPE_CLASS_TEXT);
        card.addView(hostInput, lpTop(6));
        card.addView(hint("端口"));
        portInput = input(String.valueOf(cfg.cupsPort), InputType.TYPE_CLASS_NUMBER);
        card.addView(portInput, lpTop(6));
        card.addView(hint("打印队列名"));
        queueInput = input(cfg.cupsQueue, InputType.TYPE_CLASS_TEXT);
        card.addView(queueInput, lpTop(6));

        LinearLayout act = Ui.row(this);
        TextView save = Ui.button(this, "保存", Ui.PRIMARY, 0xFFFFFFFF, 12, 44);
        TextView test = Ui.button(this, "测试连接", 0xFFF1F3F7, Ui.INK, 12, 44);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
        l1.rightMargin = Ui.dp(this, 10);
        act.addView(test, l1);
        act.addView(save, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = Ui.dp(this, 14);
        card.addView(act, alp);

        save.setOnClickListener(v -> { collect(); cfg.mode = PrinterConfig.MODE_CUPS; cfg.save(this);
            Ui.toast(this, "已保存"); refreshModes(); });
        test.setOnClickListener(v -> {
            collect();
            Ui.toast(this, "正在测试…");
            new Thread(() -> {
                CupsPrinter.Result r = CupsPrinter.probe(cfg);
                runOnUiThread(() -> Ui.toast(this, (r.ok ? "✅ " : "❌ ") + r.message));
            }).start();
        });

        // ---- USB ----
        col.addView(sectionLabel("USB 直连"));
        usbBox = Ui.col(this);
        usbBox.setBackground(Ui.round(this, Ui.CARD, 18));
        usbBox.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 16));
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.topMargin = Ui.dp(this, 8);
        col.addView(usbBox, ulp);
        refreshUsb();

        // ---- 质量 ----
        col.addView(sectionLabel("打印质量"));
        dpiRow = Ui.row(this);
        dpiRow.setPadding(0, Ui.dp(this, 8), 0, 0);
        col.addView(dpiRow);
        refreshDpi();

        TextView note = Ui.text(this,
                "兄弟代工的 GDI 机型认的是 PJL/PCL 光栅流，不是某个型号的专属命令。"
                        + "本 APP 内置了这套编码器（移植自 brlaser，已做逐字节校验），"
                        + "所以同一套协议族的机器都能直接出纸：标「已实测」的是我手上真打过的，"
                        + "其余来自 brlaser 官方「已报告可用」清单，同协议但没逐台验证。"
                        + "彩色激光、惠普/佳能/爱普生的 GDI 是另外的协议，这份表覆盖不到。",
                11.5f, Ui.INK3, false);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = Ui.dp(this, 22);
        col.addView(note, nlp);
        return root;
    }

    // ---- 机型 ----
    private void refreshModelRow() {
        if (modelBox == null) return;
        modelBox.removeAllViews();
        PrinterModels.Model m = PrinterModels.byId(cfg.modelId);
        modelBox.addView(presetRow("机型：" + m.name,
                m.sub + " · 最高 " + m.maxDpi + "dpi（点这里换）",
                () -> showModelPicker()));
    }

    private void showModelPicker() {
        final List<PrinterModels.Model> list = PrinterModels.list();
        final String[] names = new String[list.size()];
        for (int i = 0; i < list.size(); i++) names[i] = list.get(i).label();
        new AlertDialog.Builder(this)
                .setTitle("你插着的是哪台？")
                .setItems(names, (d, which) -> {
                    PrinterModels.Model m = list.get(which);
                    cfg.modelId = m.id;
                    cfg.brotherDpi = m.maxDpi >= 600 ? 600 : 300;
                    cfg.save(this);
                    refreshModelRow();
                    refreshDpi();
                    Ui.toast(this, "已选 " + m.name + "（" + cfg.brotherDpi + "dpi）");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void refreshModes() {
        modeRow.removeAllViews();
        modeRow.addView(modeCard("USB 直连", "插上就打", PrinterConfig.MODE_BROTHER_USB));
        modeRow.addView(Ui.hgap(this, 8));
        modeRow.addView(modeCard("路由器转发", "raw 9100", PrinterConfig.MODE_BROTHER_NET));
        modeRow.addView(Ui.hgap(this, 8));
        modeRow.addView(modeCard("NAS 直通", "只转发", PrinterConfig.MODE_BROTHER_CUPS));
        modeRow.addView(Ui.hgap(this, 8));
        modeRow.addView(modeCard("局域网 CUPS", "NAS 转码", PrinterConfig.MODE_CUPS));
        modeRow.addView(Ui.hgap(this, 8));
        modeRow.addView(modeCard("系统打印", "手机自带", PrinterConfig.MODE_SYSTEM));
        refreshStatus();
    }

    // ---- 实时状态 ----
    private String statusChannel() {
        if (PrinterConfig.MODE_CUPS.equals(cfg.mode)) return "NAS " + cfg.cupsHost + ":" + cfg.cupsPort
                + " · 队列 " + cfg.cupsQueue;
        if (PrinterConfig.MODE_BROTHER_CUPS.equals(cfg.mode)) return "NAS " + cfg.cupsHost + ":" + cfg.cupsPort
                + " · 队列 " + cfg.cupsQueue + "（光栅直通）";
        if (PrinterConfig.MODE_BROTHER_NET.equals(cfg.mode)) return "直连 " + cfg.netHost + ":" + cfg.netPort
                + "（raw 9100）";
        if (PrinterConfig.MODE_BROTHER_USB.equals(cfg.mode)) return "USB OTG 直连"
                + (cfg.usbTitle.isEmpty() ? "" : " · " + cfg.usbTitle);
        return "系统打印框架（由手机系统管理）";
    }

    private void refreshStatus() {
        if (stTitle == null) return;
        stTitle.setText("检测中…");
        stTitle.setTextColor(Ui.INK);
        stDetail.setText(statusChannel());
        stReason.setVisibility(View.GONE);
        stTime.setText("");
        stDot.setBackground(Ui.round(this, 0xFF9AA0AC, 5));
        probeAsync();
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
        if (isFinishing() || stTitle == null) return;
        int lv = st.level();
        int color = lv == 2 ? Ui.BAD : (lv == 1 ? 0xFFB7791F : Ui.OK);
        stTitle.setText(st.headline());
        stTitle.setTextColor(color);
        stDot.setBackground(Ui.round(this, color, 5));
        stDetail.setText(st.detail());
        String r = st.reasonText();
        if (r == null || r.isEmpty()) {
            stReason.setVisibility(View.GONE);
        } else {
            stReason.setVisibility(View.VISIBLE);
            stReason.setText(r);
            stReason.setTextColor(lv == 2 ? Ui.BAD : Ui.WARN);
        }
        stTime.setText("最近检测 "
                + new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
                .format(new java.util.Date(st.at)));
    }

    private View modeCard(String title, String sub, String mode) {
        boolean on = mode.equals(cfg.mode);
        LinearLayout c = Ui.col(this);
        c.setBackground(Ui.roundStroke(this, on ? 0xFFE8EFFD : Ui.CARD, on ? 0xFF2C5CE6 : 0xFFE9EBF0, 14));
        c.setPadding(Ui.dp(this, 12), Ui.dp(this, 11), Ui.dp(this, 12), Ui.dp(this, 11));
        c.addView(Ui.text(this, title, 13.5f, on ? 0xFF1F4FD8 : Ui.INK, true));
        c.addView(Ui.text(this, sub, 10.5f, Ui.INK3, false));
        c.setOnClickListener(v -> {
            cfg.mode = mode;
            cfg.save(this);
            refreshModes();
        });
        c.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 96),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return c;
    }

    private void refreshDpi() {
        dpiRow.removeAllViews();
        int[] opts = {200, 300};
        for (int i = 0; i < opts.length; i++) {
            TextView c = Ui.chip(this, opts[i] + " dpi", cfg.dpi == opts[i]);
            final int d = opts[i];
            c.setOnClickListener(v -> { cfg.dpi = d; cfg.save(this); refreshDpi(); });
            dpiRow.addView(c);
            if (i == 0) dpiRow.addView(Ui.hgap(this, 8));
        }
    }

    private void refreshUsb() {
        usbBox.removeAllViews();
        List<UsbPrinter.Device> devs = UsbPrinter.list(this);
        usbBox.addView(Ui.text(this, devs.isEmpty() ? "没检测到 USB 设备" : "已插入 " + devs.size() + " 台设备",
                13.5f, Ui.INK, true));
        for (UsbPrinter.Device d : devs) {
            LinearLayout row = Ui.row(this);
            row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
            String pname = d.dev.getProductName();
            if (pname == null || pname.trim().isEmpty()) pname = UsbPrinter.describe(d.dev);
            final String name = pname;
            TextView t = Ui.text(this, name, 12.5f, Ui.INK2, false);
            row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView pick = Ui.text(this, "选为打印机", 11.5f, Ui.PRIMARY, true);
            pick.setOnClickListener(v -> {
                cfg.usbVendor = d.dev.getVendorId();
                cfg.usbProduct = d.dev.getProductId();
                cfg.usbTitle = name;
                cfg.mode = PrinterConfig.MODE_BROTHER_USB;
                cfg.save(this);
                Ui.toast(this, "已记录：" + name);
                refreshModes();
            });
            row.addView(pick);
            usbBox.addView(row);
        }
        TextView tip = Ui.text(this, "插上打印机、给 USB 权限，就能直接打。走路由器也行：USB 插路由器，开 raw 9100。",
                11, Ui.INK3, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        usbBox.addView(tip, lp);
    }

    private LinearLayout scanResultBox;

    private void scanLan(TextView btn) {
        btn.setEnabled(false);
        btn.setText("扫描中…（最多 20 秒）");
        scanResultBox.removeAllViews();
        new Thread(() -> {
            String prefix = localPrefix();
            if (prefix == null) {
                runOnUiThread(() -> {
                    btn.setEnabled(true);
                    btn.setText("自动扫描局域网打印服务");
                    Ui.toast(this, "先连上家里的 WiFi");
                });
                return;
            }
            java.util.List<String> found =
                    java.util.Collections.synchronizedList(new java.util.ArrayList<>());
            java.util.concurrent.ExecutorService pool =
                    java.util.concurrent.Executors.newFixedThreadPool(32);
            for (int i = 1; i < 255; i++) {
                final String ip = prefix + i;
                pool.submit(() -> {
                    if (portOpen(ip, 9100)) found.add(ip + "|9100");
                    if (portOpen(ip, 631)) found.add(ip + "|631");
                });
            }
            pool.shutdown();
            try {
                pool.awaitTermination(25, java.util.concurrent.TimeUnit.SECONDS);
            } catch (Exception ignored) {}
            runOnUiThread(() -> {
                btn.setEnabled(true);
                btn.setText("自动扫描局域网打印服务");
                if (found.isEmpty()) {
                    Ui.toast(this, "没扫到 9100 / 631 打印服务，确认手机连的是家里 WiFi");
                    return;
                }
                java.util.Collections.sort(found);
                for (final String entry : found) {
                    final String[] hp = entry.split("\\|");
                    final String ip = hp[0];
                    final int port = Integer.parseInt(hp[1]);
                    String label = port == 631
                            ? ip + " : 631    CUPS / IPP   ← 点我走 NAS"
                            : ip + " : 9100   直连打印机   ← 点我直发";
                    TextView row = Ui.text(this, label, 13, Ui.PRIMARY, false);
                    row.setPadding(Ui.dp(this, 12), Ui.dp(this, 13), Ui.dp(this, 12), Ui.dp(this, 13));
                    row.setBackground(Ui.round(this, 0xFFF2F6FE, 10));
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.topMargin = Ui.dp(this, 8);
                    scanResultBox.addView(row, rlp);
                    row.setOnClickListener(v -> {
                        if (port == 631) {
                            hostInput.setText(ip);
                            portInput.setText("631");
                            String q = discoverQueue(ip);
                            if (q != null && !q.trim().isEmpty()) {
                                queueInput.setText(q);
                                Ui.toast(this, "已填入 " + ip + "，队列 " + q);
                            } else {
                                Ui.toast(this, "已填入 " + ip + "，队列名请到 CUPS 页面对一下");
                            }
                            cfg.mode = PrinterConfig.MODE_CUPS;
                        } else {
                            netHostInput.setText(ip);
                            netPortInput.setText("9100");
                            cfg.mode = PrinterConfig.MODE_BROTHER_NET;
                            Ui.toast(this, "已填入 " + ip + "，可以直发");
                        }
                        collect();
                        cfg.save(PrinterSetupActivity.this);
                        refreshModes();
                    });
                }
            });
        }).start();
    }

    private boolean portOpen(String ip, int port) {
        java.net.Socket s = new java.net.Socket();
        try {
            s.connect(new java.net.InetSocketAddress(ip, port), 350);
            return true;
        } catch (Exception ignored) {
            return false;
        } finally {
            try { s.close(); } catch (Exception ignored) {}
        }
    }

    /** 从 CUPS 网页上把第一个打印队列名抓出来，省得手填 */
    private String discoverQueue(String host) {
        java.io.InputStream in = null;
        try {
            java.net.HttpURLConnection c =
                    (java.net.HttpURLConnection) new java.net.URL("http://" + host + ":631/printers/").openConnection();
            c.setConnectTimeout(4000);
            c.setReadTimeout(5000);
            if (c.getResponseCode() != 200) return null;
            in = c.getInputStream();
            byte[] buf = new byte[16384];
            int n = in.read(buf);
            if (n <= 0) return null;
            String html = new String(buf, 0, n, "UTF-8");
            java.util.regex.Matcher m =
                    java.util.regex.Pattern.compile("/printers/([A-Za-z0-9_\\-\\.]+)").matcher(html);
            if (m.find()) {
                String q = m.group(1);
                if (!"".equals(q)) return q;
            }
            return null;
        } catch (Exception e) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) {}
        }
    }

    private String localPrefix() {
        try {
            java.util.Enumeration<java.net.NetworkInterface> en =
                    java.net.NetworkInterface.getNetworkInterfaces();
            while (en.hasMoreElements()) {
                java.net.NetworkInterface ni = en.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                java.util.Enumeration<java.net.InetAddress> ia = ni.getInetAddresses();
                while (ia.hasMoreElements()) {
                    java.net.InetAddress a = ia.nextElement();
                    if (a instanceof java.net.Inet4Address && !a.isLoopbackAddress()) {
                        String s = a.getHostAddress();
                        int dot = s.lastIndexOf('.');
                        if (dot > 0) return s.substring(0, dot + 1);
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private void printTestPage() {
        collect();
        cfg.save(this);
        Doc d = new Doc();
        d.id = DocStore.newId();
        d.title = "打印测试页";
        d.kind = "text";
        d.fontPt = 12;
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",
                java.util.Locale.CHINA);
        String model;
        if (PrinterConfig.MODE_BROTHER_CUPS.equals(cfg.mode)) {
            model = cfg.modelName() + "（经 NAS " + cfg.cupsHost + ":" + cfg.cupsPort
                    + " 队列 " + cfg.cupsQueue + " · 光栅直通）";
        } else if (PrinterConfig.MODE_CUPS.equals(cfg.mode)) {
            model = cfg.modelName() + "（经 NAS " + cfg.cupsHost + ":" + cfg.cupsPort
                    + " 队列 " + cfg.cupsQueue + "）";
        } else if (PrinterConfig.MODE_BROTHER_NET.equals(cfg.mode)) {
            model = cfg.modelName() + " · 网络直连 " + cfg.netHost + ":" + cfg.netPort + "（兄弟光栅协议）";
        } else if (PrinterConfig.MODE_SYSTEM.equals(cfg.mode)) {
            model = "手机系统打印服务";
        } else {
            model = cfg.modelName() + "（USB 直连 · 兄弟光栅协议）";
        }
        d.html = "<p><b>轻墨打印 · 测试页 v1.7</b></p>"
                + "<p>你能看到这张纸，说明通道是通的。</p>"
                + "<p>打印机：" + model + "</p>"
                + "<p>时间：" + sdf.format(new java.util.Date()) + "</p>"
                + "<p>--------------------------------------------</p>"
                + "<p>看这一行的清晰度：ABCDEFG abcdefg 0123456789</p>"
                + "<p>中文测试：二手摩托车回收估价 · 车况标签</p>"
                + "<p>■■■■■■■■■■■■■■■■■■■■■■■■■■</p>"
                + "<p>整体缩小一半 = 分辨率设置不对</p>"
                + "<p>整张空白 = 通了但数据没被识别</p>"
                + "<p>完全没动静 = USB 没通或权限没给</p>";
        d.updated = System.currentTimeMillis();
        new DocStore(this).save(d);
        Intent i = new Intent(this, PreviewActivity.class);
        i.putExtra("docId", d.id);
        startActivity(i);
    }

    private void collect() {
        if (netHostInput != null) cfg.netHost = netHostInput.getText().toString().trim();
        if (netPortInput != null) {
            try { cfg.netPort = Integer.parseInt(netPortInput.getText().toString().trim()); } catch (Exception ignored) {}
        }
        cfg.cupsHost = hostInput.getText().toString().trim();
        try { cfg.cupsPort = Integer.parseInt(portInput.getText().toString().trim()); } catch (Exception ignored) {}
        String q = queueInput.getText().toString().trim();
        cfg.cupsQueue = q.isEmpty() ? "Lenovo-M7605D" : q;
    }

    private View presetRow(String title, String sub, final Runnable action) {
        LinearLayout row = Ui.col(this);
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 11), Ui.dp(this, 12), Ui.dp(this, 11));
        row.setBackground(Ui.round(this, Ui.CARD, 12));
        row.addView(Ui.text(this, title, 13.5f, Ui.INK, true));
        row.addView(Ui.text(this, sub, 11f, Ui.INK3, false));
        row.setOnClickListener(v -> action.run());
        return row;
    }

    private View divider() {
        View v = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1));
        lp.leftMargin = Ui.dp(this, 12);
        lp.rightMargin = Ui.dp(this, 12);
        v.setLayoutParams(lp);
        v.setBackgroundColor(0xFFF0F1F4);
        return v;
    }

    private TextView sectionLabel(String s) {
        TextView t = Ui.section(this, s);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 22);
        t.setLayoutParams(lp);
        return t;
    }

    private TextView hint(String s) {
        TextView t = Ui.text(this, s, 11.5f, Ui.INK3, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 10);
        t.setLayoutParams(lp);
        return t;
    }

    private EditText input(String value, int type) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setInputType(type);
        e.setTextSize(14);
        e.setTextColor(Ui.INK);
        e.setBackground(Ui.round(this, 0xFFF4F5F8, 10));
        e.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        e.setSingleLine(true);
        return e;
    }

    private LinearLayout.LayoutParams lpTop(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, top);
        return lp;
    }
}
