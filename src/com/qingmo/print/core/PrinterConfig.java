package com.qingmo.print.core;

import android.content.Context;
import android.content.SharedPreferences;

/** 打印机与输出设置 */
public class PrinterConfig {

    /** 局域网 CUPS（NAS/电脑） */
    public static final String MODE_CUPS = "cups";
    /** Android 系统打印框架 */
    public static final String MODE_SYSTEM = "system";
    /** USB OTG 直连（Brother GDI 协议，M7605D 用这个） */
    public static final String MODE_BROTHER_USB = "brother_usb";
    /** 路由器 raw 9100 转发 */
    public static final String MODE_BROTHER_NET = "brother_net";
    /** 走 NAS 的 CUPS，但直接发已编码的兄弟光栅（不发 PDF，不经过 brlaser 转换） */
    public static final String MODE_BROTHER_CUPS = "brother_cups";

    public String mode = MODE_BROTHER_USB;

    public String cupsHost = "192.168.1.100";
    public int cupsPort = 631;
    public String cupsQueue = "Lenovo-M7605D";
    public String cupsUser = "qingmo";

    public String netHost = "192.168.1.1";
    public int netPort = 9100;

    /** 机型表里的 id（见 PrinterModels），只影响显示与默认 dpi */
    public String modelId = PrinterModels.defaultId();

    public int dpi = 300;
    public int brotherDpi = 300;
    public int copies = 1;
    public boolean duplex = false;
    public int paper = 0;

    public int usbVendor = 0;
    public int usbProduct = 0;
    public String usbTitle = "";

    private static final String P = "qingmo_printer";

    public static PrinterConfig load(Context c) {
        SharedPreferences sp = c.getSharedPreferences(P, 0);
        PrinterConfig x = new PrinterConfig();
        x.mode = sp.getString("mode", MODE_BROTHER_USB);
        x.cupsHost = sp.getString("cupsHost", x.cupsHost);
        x.cupsPort = sp.getInt("cupsPort", 631);
        x.cupsQueue = sp.getString("cupsQueue", x.cupsQueue);
        x.cupsUser = sp.getString("cupsUser", "qingmo");
        x.netHost = sp.getString("netHost", x.netHost);
        x.netPort = sp.getInt("netPort", 9100);
        x.modelId = sp.getString("modelId", PrinterModels.defaultId());
        x.dpi = sp.getInt("dpi", 300);
        x.brotherDpi = sp.getInt("brotherDpi", 300);
        x.copies = sp.getInt("copies", 1);
        x.duplex = sp.getBoolean("duplex", false);
        x.paper = sp.getInt("paper", 0);
        x.usbVendor = sp.getInt("usbVendor", 0);
        x.usbProduct = sp.getInt("usbProduct", 0);
        x.usbTitle = sp.getString("usbTitle", "");
        return x;
    }

    public void save(Context c) {
        c.getSharedPreferences(P, 0).edit()
                .putString("mode", mode)
                .putString("cupsHost", cupsHost)
                .putInt("cupsPort", cupsPort)
                .putString("cupsQueue", cupsQueue)
                .putString("cupsUser", cupsUser)
                .putString("netHost", netHost)
                .putInt("netPort", netPort)
                .putString("modelId", modelId)
                .putInt("dpi", dpi)
                .putInt("brotherDpi", brotherDpi)
                .putInt("copies", copies)
                .putBoolean("duplex", duplex)
                .putInt("paper", paper)
                .putInt("usbVendor", usbVendor)
                .putInt("usbProduct", usbProduct)
                .putString("usbTitle", usbTitle)
                .apply();
    }

    /** 当前选中的机型显示名 */
    public String modelName() {
        return PrinterModels.byId(modelId).name;
    }

    public boolean isBrother() {
        return MODE_BROTHER_USB.equals(mode) || MODE_BROTHER_NET.equals(mode)
                || MODE_BROTHER_CUPS.equals(mode);
    }

    public String cupsUri() {
        return "ipp://" + cupsHost + ":" + cupsPort + "/printers/" + cupsQueue;
    }
}
