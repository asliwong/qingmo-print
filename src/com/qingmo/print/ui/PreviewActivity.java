package com.qingmo.print.ui;

import android.app.Activity;
import android.app.ProgressDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.qingmo.print.R;
import com.qingmo.print.core.BrotherRaster;
import com.qingmo.print.core.CupsPrinter;
import com.qingmo.print.core.Doc;
import com.qingmo.print.core.DocStore;
import com.qingmo.print.core.PageComposer;
import com.qingmo.print.core.PdfExporter;
import com.qingmo.print.core.PdfPrintAdapter;
import com.qingmo.print.core.PrinterConfig;
import com.qingmo.print.core.RawPrinter;
import com.qingmo.print.core.Renderer;
import com.qingmo.print.core.UsbPrinter;
import com.qingmo.print.util.Ui;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class PreviewActivity extends Activity {

    private Doc doc;
    private DocStore store;
    private PrinterConfig cfg;
    private LinearLayout pagesBox;
    private TextView metaText;
    private TextView paperChip, copiesChip, duplexChip;
    private PageComposer.Pager pager;
    private List<Bitmap> previews = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new DocStore(this);
        String id = getIntent().getStringExtra("docId");
        doc = store.get(id);
        if (doc == null) { Ui.toast(this, "文档不见了"); finish(); return; }
        cfg = PrinterConfig.load(this);
        doc.paper = cfg.paper;
        Ui.statusBar(this, Ui.BG, true);
        setContentView(build());
        registerUsb();
        updateChips();
        renderPreview();
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);

        // 顶栏
        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        ImageView back = Ui.icon(this, R.drawable.ic_back, 21, Ui.INK);
        FrameLayout backWrap = new FrameLayout(this);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(Ui.dp(this, 21), Ui.dp(this, 21));
        ilp.gravity = Gravity.CENTER;
        backWrap.addView(back, ilp);
        backWrap.setOnClickListener(v -> finish());
        bar.addView(backWrap, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        LinearLayout tcol = Ui.col(this);
        TextView t = Ui.text(this, doc.title, 15, Ui.INK, true);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        tcol.addView(t);
        metaText = Ui.text(this, "正在排版…", 11.5f, Ui.INK3, false);
        tcol.addView(metaText);
        bar.addView(tcol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (doc.editable()) {
            TextView edit = Ui.text(this, "编辑", 13, Ui.PRIMARY, true);
            edit.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6));
            edit.setOnClickListener(v -> {
                Intent i = new Intent(this, EditorActivity.class);
                i.putExtra("docId", doc.id);
                startActivity(i);
            });
            bar.addView(edit);
        }
        root.addView(bar);

        // 预览区
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        pagesBox = Ui.col(this);
        pagesBox.setPadding(Ui.dp(this, 22), Ui.dp(this, 6), Ui.dp(this, 22), Ui.dp(this, 20));
        sv.addView(pagesBox);
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 底部操作条
        LinearLayout bottom = Ui.col(this);
        bottom.setBackgroundColor(0xFFFFFFFF);
        bottom.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 16));
        bottom.setElevation(Ui.dp(this, 14));

        LinearLayout chips = Ui.row(this);
        paperChip = Ui.chip(this, "A4", doc.paper == 0);
        paperChip.setOnClickListener(v -> {
            doc.paper = doc.paper == 0 ? 1 : 0;
            cfg.paper = doc.paper;
            cfg.save(this);
            updateChips();
            renderPreview();
        });
        copiesChip = Ui.chip(this, "1 份", true);
        copiesChip.setOnClickListener(v -> {
            cfg.copies = cfg.copies >= 5 ? 1 : cfg.copies + 1;
            cfg.save(this);
            updateChips();
        });
        duplexChip = Ui.chip(this, "单面", false);
        duplexChip.setOnClickListener(v -> {
            cfg.duplex = !cfg.duplex;
            cfg.save(this);
            updateChips();
        });
        chips.addView(paperChip);
        chips.addView(Ui.hgap(this, 8));
        chips.addView(copiesChip);
        chips.addView(Ui.hgap(this, 8));
        chips.addView(duplexChip);
        bottom.addView(chips);

        TextView print = Ui.button(this, "打印", Ui.PRIMARY, 0xFFFFFFFF, 16, 52);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        plp.topMargin = Ui.dp(this, 12);
        bottom.addView(print, plp);
        print.setOnClickListener(v -> doPrint());
        root.addView(bottom);
        return root;
    }

    private void updateChips() {
        paperChip.setText(doc.paper == 0 ? "A4" : "A5");
        paperChip.setBackground(Ui.round(this, Ui.PRIMARY, 12));
        copiesChip.setText(cfg.copies + " 份");
        duplexChip.setText(cfg.duplex ? "双面" : "单面");
        duplexChip.setBackground(Ui.round(this, cfg.duplex ? Ui.PRIMARY : 0xFFF0F2F6, 12));
        duplexChip.setTextColor(cfg.duplex ? 0xFFFFFFFF : Ui.INK2);
    }

    private void renderPreview() {
        metaText.setText("正在排版…");
        pagesBox.removeAllViews();
        new Thread(() -> {
            try {
                if (pager != null) pager.close();
                pager = Renderer.pager(this, doc, doc.paper, doc.marginMm);
                final int n = pager.pageCount();
                final List<Bitmap> bms = new ArrayList<>();
                for (int i = 0; i < Math.min(n, 4); i++) bms.add(pager.render(i, 96));
                runOnUiThread(() -> {
                    previews.clear();
                    previews.addAll(bms);
                    metaText.setText(n + " 页 · " + (doc.paper == 0 ? "A4" : "A5")
                            + " · " + doc.marginMm + "mm 边距");
                    for (int i = 0; i < bms.size(); i++) addPageView(bms.get(i), i + 1, i == bms.size() - 1 && n > 4);
                });
            } catch (Throwable e) {
                runOnUiThread(() -> metaText.setText("排版失败：" + e.getClass().getSimpleName()));
            }
        }).start();
    }

    private void addPageView(Bitmap bm, int pageNo, boolean more) {
        FrameLayout wrap = new FrameLayout(this);
        wrap.setBackground(Ui.roundStroke(this, 0xFFFFFFFF, 0xFFE4E7EE, 6));
        wrap.setElevation(Ui.dp(this, 2));
        ImageView iv = new ImageView(this);
        iv.setImageBitmap(bm);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        wrap.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 14);
        wrap.setLayoutParams(lp);
        pagesBox.addView(wrap);

        TextView label = Ui.text(this, more ? "第 " + pageNo + " 页 · 后面还有" : "第 " + pageNo + " 页",
                11, Ui.INK3, false);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 2));
        pagesBox.addView(label);
    }

    private void doPrint() {
        final ProgressDialog pd = new ProgressDialog(this);
        pd.setMessage("正在生成打印文件…");
        pd.setCancelable(false);
        pd.show();

        new Thread(() -> {
            try {
                if (cfg.isBrother()) {
                    printBrother(pd);
                    return;
                }
                PageComposer.Pager p = Renderer.pager(this, doc, doc.paper, doc.marginMm);
                File pdf = new File(getCacheDir(), "print_" + System.currentTimeMillis() + ".pdf");
                int safeDpi = Math.min(Math.max(cfg.dpi, 150), 300);
                PdfExporter.export(p, doc.paper, pdf, safeDpi, 88);
                int pages = p.pageCount();
                p.close();

                if (PrinterConfig.MODE_SYSTEM.equals(cfg.mode)) {
                    runOnUiThread(() -> {
                        pd.dismiss();
                        PrintManager pm = (PrintManager) getSystemService(PRINT_SERVICE);
                        PrintAttributes attrs = new PrintAttributes.Builder()
                                .setMediaSize(doc.paper == 0
                                        ? PrintAttributes.MediaSize.ISO_A4
                                        : PrintAttributes.MediaSize.ISO_A5)
                                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                                .build();
                        pm.print(doc.title, new PdfPrintAdapter(pdf, pages), attrs);
                    });
                    return;
                }

                // 局域网 CUPS
                byte[] data = new byte[(int) pdf.length()];
                java.io.FileInputStream in = new java.io.FileInputStream(pdf);
                int r = in.read(data);
                in.close();
                final CupsPrinter.Result res = CupsPrinter.printPdf(cfg, data, doc.title, 20000);
                runOnUiThread(() -> {
                    pd.dismiss();
                    if (res.ok) {
                        Ui.toast(this, "已发送到打印机，去取纸吧");
                    } else {
                        showCupsError(res.message);
                    }
                });
            } catch (Throwable e) {
                runOnUiThread(() -> {
                    pd.dismiss();
                    Ui.toast(this, "生成失败：" + e.getClass().getSimpleName());
                });
            }
        }).start();
    }

    // ---------------- Brother 直连（M7605D 用这条） ----------------

    private byte[] pendingData;

    private final BroadcastReceiver usbReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (i == null || !UsbPrinter.ACTION_USB_PERMISSION.equals(i.getAction())) return;
            boolean granted = i.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false);
            if (!granted) {
                Ui.toast(PreviewActivity.this, "没给 USB 权限，打印不了");
                return;
            }
            final byte[] data = pendingData;
            pendingData = null;
            if (data == null) return;
            final UsbPrinter.Device dev = pickDevice();
            if (dev == null) {
                Ui.toast(PreviewActivity.this, "打印机不在了，检查一下 USB 线");
                return;
            }
            new Thread(() -> {
                final int n = sendUsb(dev, data);
                runOnUiThread(() -> {
                    if (n > 0) Ui.toast(PreviewActivity.this, "已发送 " + (n / 1024) + " KB，等它走纸");
                    else Ui.toast(PreviewActivity.this, "发送失败，拔插一下 USB 再试");
                });
            }).start();
        }
    };

    private void registerUsb() {
        IntentFilter f = new IntentFilter(UsbPrinter.ACTION_USB_PERMISSION);
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(usbReceiver, f, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(usbReceiver, f);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(usbReceiver); } catch (Throwable ignored) {}
        if (pager != null) pager.close();
        super.onDestroy();
    }

    private UsbPrinter.Device pickDevice() {
        List<UsbPrinter.Device> ds = UsbPrinter.list(this);
        UsbPrinter.Device best = null;
        for (UsbPrinter.Device d : ds) {
            if (d.dev.getVendorId() == cfg.usbVendor && d.dev.getProductId() == cfg.usbProduct) return d;
            if (best == null && (d.dev.getVendorId() == 0x17ef || d.isPrinterClass)) best = d;
        }
        if (best != null) return best;
        return ds.isEmpty() ? null : ds.get(0);
    }

    private int sendUsb(UsbPrinter.Device dev, byte[] data) {
        UsbPrinter.Port port = UsbPrinter.open(this, dev.dev);
        if (port == null) return -1;
        int n = UsbPrinter.write(this, port, data, 20000);
        UsbPrinter.close(port);
        return n;
    }

    private void printBrother(final ProgressDialog pd) {
        try {
            PageComposer.Pager p = Renderer.pager(this, doc, doc.paper, doc.marginMm);
            final String paperName = doc.paper == 0 ? "A4" : "A5";
            final int dpi = cfg.brotherDpi >= 600 ? 600 : 300;
            runOnUiThread(() -> pd.setMessage(dpi + "dpi 正在生成光栅数据…"));
            byte[] data = BrotherRaster.build(p, dpi, paperName, cfg.duplex, cfg.copies, null);
            p.close();

            if (PrinterConfig.MODE_BROTHER_CUPS.equals(cfg.mode)) {
                final CupsPrinter.Result r = CupsPrinter.printRaw(cfg, data, doc.title, 30000);
                runOnUiThread(() -> {
                    pd.dismiss();
                    if (r.ok) Ui.toast(this, "已交给 NAS 转发，等它走纸");
                    else showCupsError(r.message);
                });
                return;
            }

            if (PrinterConfig.MODE_BROTHER_NET.equals(cfg.mode)) {
                final RawPrinter.Result r = RawPrinter.send(cfg.netHost, cfg.netPort, data, 30000);
                runOnUiThread(() -> {
                    pd.dismiss();
                    if (r.ok) Ui.toast(this, r.message);
                    else showNetError(r.message);
                });
                return;
            }

            final UsbPrinter.Device dev = pickDevice();
            if (dev == null) {
                runOnUiThread(() -> {
                    pd.dismiss();
                    showNoDevice();
                });
                return;
            }
            if (!UsbPrinter.hasPermission(this, dev.dev)) {
                pendingData = data;
                runOnUiThread(() -> {
                    pd.dismiss();
                    UsbPrinter.requestPermission(PreviewActivity.this, dev.dev);
                    Ui.toast(PreviewActivity.this, "在弹出的窗口里点“允许”，会自动继续打印");
                });
                return;
            }
            final int sent = sendUsb(dev, data);
            runOnUiThread(() -> {
                pd.dismiss();
                if (sent > 0) Ui.toast(this, "已发送 " + (sent / 1024) + " KB，等它走纸");
                else Ui.toast(this, "发送失败：可能被别的打印 APP 占着 USB，先杀掉趣打印再试");
            });
        } catch (Throwable e) {
            runOnUiThread(() -> {
                pd.dismiss();
                String m = e.getMessage();
                Ui.toast(this, "生成失败：" + e.getClass().getSimpleName() + (m == null ? "" : " " + m));
            });
        }
    }

    private void showNoDevice() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("没找到打印机")
                .setMessage("USB 线插好了吗？手机上要接 OTG 转接头，打印机要开机。\n\n"
                        + "如果插着也没反应：手机的 OTG 开关可能没打开（设置里搜 OTG）。\n\n"
                        + "想走路由器转发的话，去打印机设置里把输出方式改成「路由器转发」。")
                .setPositiveButton("去设置", (d, w) -> startActivity(new Intent(this, PrinterSetupActivity.class)))
                .setNegativeButton("关闭", null)
                .show();
    }

    private void showNetError(String msg) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("路由器没接住")
                .setMessage(msg + "\n\n地址现在填的是 " + cfg.netHost + ":" + cfg.netPort
                        + "\n路由器要开“打印服务器 / raw 9100”，打印机 USB 插在路由器上。")
                .setPositiveButton("去设置", (d, w) -> startActivity(new Intent(this, PrinterSetupActivity.class)))
                .setNegativeButton("关闭", null)
                .show();
    }

    private void showCupsError(String msg) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("没打出来")
                .setMessage(msg + "\n\n检查：\n· NAS 上的 CUPS 是否开机、地址是否为 "
                        + cfg.cupsHost + ":" + cfg.cupsPort + "\n· 队列名是否叫 " + cfg.cupsQueue)
                .setPositiveButton("去设置", (d, w) -> startActivity(new Intent(this, PrinterSetupActivity.class)))
                .setNegativeButton("关闭", null)
                .show();
    }
}
