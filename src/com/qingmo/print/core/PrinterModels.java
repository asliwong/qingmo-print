package com.qingmo.print.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 打印机机型表。
 *
 * 本 App 走的不是"一个型号一份驱动"，而是兄弟（Brother）黑白激光的
 * PJL + PCL 光栅流（编码器移植自 brlaser，已逐字节校验）。
 * 所以只要打印机吃这套光栅流，就能打 —— 机型表的作用是：
 *   1. 让你在列表里找到自己那台，不用猜；
 *   2. 顺手把该机型的最高分辨率带上（300 / 600）。
 *
 * 数据来源分两档，界面上有标注：
 *   tested = true  作者真机实测过；
 *   tested = false 来自 brlaser 官方 README 的"已报告可用"机型清单，
 *                  与实测机型同属一套光栅协议，但作者没有这台机器，未逐台验证。
 *
 * 不支持：彩色激光（HL-3040CN / MFC-9xxxCDN 这类）、喷墨、以及各家的
 * 非兄弟引擎机型（惠普、佳能、爱普生走的是另外的协议）。
 */
public final class PrinterModels {

    public static final class Model {
        public final String id;
        public final String name;
        public final String sub;
        public final int maxDpi;
        public final boolean tested;

        Model(String id, String name, String sub, int maxDpi, boolean tested) {
            this.id = id;
            this.name = name;
            this.sub = sub;
            this.maxDpi = maxDpi;
            this.tested = tested;
        }

        public String label() {
            return name + (tested ? "（已实测）" : "");
        }
    }

    private PrinterModels() {}

    /** 官方 brlaser 清单 + 联想贴牌 + 作者实测机型 */
    private static final Model[] ALL = new Model[] {
        // ---- 实测 ----
        new Model("lenovo_m7605d", "联想 M7605D", "USB 直连 · 兄弟代工 GDI · 600dpi", 600, true),
        new Model("lenovo_m7216nwa", "联想 M7216NWA", "网络 9100 / NAS · 兄弟 GDI · 600dpi", 600, true),

        // ---- 同族推定（brlaser 已报告可用）----
        new Model("br_dcp_1510", "兄弟 DCP-1510 系列",
                "DCP-1510 / 1512 / 1518 / 1519", 600, false),
        new Model("br_dcp_1600", "兄弟 DCP-1600 系列",
                "DCP-1602 / 1608 / 1618W / 1619", 600, false),
        new Model("br_dcp_70x0", "兄弟 DCP-7030 / 7040 / 7055 系列",
                "DCP-7030 / 7040 / 7055 / 7055W / 7060D / 7065DN / 7070DW", 600, false),
        new Model("br_dcp_7080", "兄弟 DCP-7080 / 7080D / 7180DN",
                "国内常见入门一体机", 600, false),
        new Model("br_dcp_l25xx", "兄弟 DCP-L2500 / L2520 / L2540 / L2550 系列",
                "DCP-L2500D / L2510D / L2520D / L2520DW / L2535DW / L2537DW / L2540DW / L2550DW", 600, false),

        new Model("br_hl_1110", "兄弟 HL-1110 系列",
                "HL-1110 / 1111 / 1112 / 1118 / 1119", 600, false),
        new Model("br_hl_1200", "兄弟 HL-1200 系列",
                "HL-1200 / 1201 / 1202 / 1208 / 1210W / 1218W", 600, false),
        new Model("br_hl_20xx", "兄弟 HL-2030 / 2140 / 2170W / 2240 系列",
                "HL-2030 / 2040 / 2045 / 2070N / 2130 / 2140 / 2150N / 2170W / 2220 / 2240 / 2240D / 2250DN / 2260D / 2270DW", 600, false),
        new Model("br_hl_50xx", "兄弟 HL-5030 / 5240 / 5350 / 5440 系列",
                "HL-5030 / 5040 / 5050 / 5140 / 5150 / 5170 / 5240 / 5250DN / 5340D / 5350DN / 5370DW / 5440D / 5450DN / 5470DW", 600, false),
        new Model("br_hl_l23xx", "兄弟 HL-L2300 / L2320 / L2360 / L2380 系列",
                "HL-L2300D / L2305 / L2310D / L2320D / L2340D / L2350DW / L2360D / L2365DW / L2375DW / L2380DW / L2390DW / L2395DW", 600, false),

        new Model("br_mfc_1810", "兄弟 MFC-1810 系列",
                "MFC-1810 / 1811 / 1813 / 1816 / 1818 / 1819", 600, false),
        new Model("br_mfc_1900", "兄弟 MFC-1906 / 1908 / 1910W / 1919NW",
                "带复印扫描的入门一体机", 600, false),
        new Model("br_mfc_73xx", "兄弟 MFC-7240 / 7360 / 7460 系列",
                "MFC-7240 / 7320 / 7340 / 7360N / 7365DN / 7420 / 7450 / 7460DN / 7470D / 7840W / 7860DN", 600, false),
        new Model("br_mfc_l27xx", "兄弟 MFC-L2700 / L2710 / L2750 系列",
                "MFC-L2700DN / L2700DW / L2710DW / L2715DW / L2720DW / L2740DW / L2750DW", 600, false),

        // ---- 兜底 ----
        new Model("br_generic", "其它兄弟黑白激光（通用光栅）",
                "上面没列到的兄弟系机型，先选这个试；能出纸就说明协议对上了", 600, false),
    };

    public static List<Model> list() {
        List<Model> l = new ArrayList<>();
        for (Model m : ALL) l.add(m);
        return l;
    }

    public static Model byId(String id) {
        for (Model m : ALL) if (m.id.equals(id)) return m;
        return ALL[0];
    }

    public static String defaultId() {
        return ALL[0].id;
    }
}
