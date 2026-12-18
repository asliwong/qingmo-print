package com.qingmo.print.core;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * 打印机实时状态。
 * - CUPS 模式：IPP Get-Printer-Attributes（0x000B），拿 printer-state / 队列任务数 / 耗材余量。
 * - 直连 9100 模式：TCP 连通性探测 + 尽力而为的 PJL INFO STATUS（部分机型会回读，不回也不影响）。
 * - USB / 系统模式：状态由系统掌握，这里只给出通道说明。
 */
public final class PrinterStatus {

    public boolean reachable;
    public String channel = "";
    public int state = -1;          // 3 空闲 4 打印中 5 暂停；-2 未知
    public String reasons = "";
    public String message = "";
    public String model = "";
    public String panel = "";      // 打印机面板文字（PJL DISPLAY），如 "休眠" "就绪" "缺纸"
    public int queued = -1;
    public int toner = -999;        // 百分比；-1 表示打印机未上报
    public int drum = -999;
    public long at;

    public static PrinterStatus probe(PrinterConfig cfg, int timeoutMs) {
        if (PrinterConfig.MODE_CUPS.equals(cfg.mode)
                || PrinterConfig.MODE_BROTHER_CUPS.equals(cfg.mode)) return ipp(cfg, timeoutMs);
        if (PrinterConfig.MODE_BROTHER_NET.equals(cfg.mode)) return raw(cfg, timeoutMs);
        PrinterStatus s = new PrinterStatus();
        s.at = System.currentTimeMillis();
        s.state = -2;
        s.reachable = true;
        s.channel = PrinterConfig.MODE_SYSTEM.equals(cfg.mode) ? "系统打印（手机自带）" : "USB OTG 直连";
        if (!PrinterConfig.MODE_SYSTEM.equals(cfg.mode) && cfg.usbTitle != null && !cfg.usbTitle.isEmpty()) {
            s.channel = "USB OTG · " + cfg.usbTitle;
        }
        return s;
    }

    public String headline() {
        if (!reachable) return "离线 · 连不上";
        if (state == 5) return panel != null && !panel.isEmpty() ? panel : "需要处理";
        if (panelProblem()) return panel;
        if (hasProblem()) {
            String r = reasonText();
            if (r != null && !r.isEmpty()) return r;
        }
        if (state == 3) {
            if (panel != null && !panel.isEmpty() && !"就绪".equals(panel) && !"准备就绪".equals(panel)) {
                return "在线 · " + panel;
            }
            return "在线 · 空闲";
        }
        if (state == 4) return "正在打印";
        if (state == 5) return "已暂停";
        if (state == -2) return "就绪";
        return "在线";
    }

    /** 颜色提示等级：0 正常 / 1 注意 / 2 故障 */
    private boolean panelProblem() {
        if (panel == null || panel.isEmpty()) return false;
        String p = panel;
        String[] bad = {"缺纸", "卡纸", "墨粉", "碳粉", "无纸", "打开", "关闭", "更换", "故障", "错误", "忙", "卡住", "兼容"};
        for (String b : bad) if (p.contains(b)) return true;
        return false;
    }

    public boolean hasProblem() {
        if (panelProblem()) return true;
        if (!reachable) return true;
        String r = reasons == null ? "" : reasons.trim();
        return !(r.isEmpty() || "none".equals(r));
    }

    public int level() {
        if (!reachable) return 2;
        if (state == 5) return 2;
        if (panelProblem()) return 1;
        if (hasProblem()) return 1;
        if (state == 4) return 1;
        if (toner >= 0 && toner <= 5) return 1;
        if (drum >= 0 && drum <= 5) return 1;
        return 0;
    }

    public String detail() {
        StringBuilder sb = new StringBuilder();
        if (channel != null && !channel.isEmpty()) sb.append(channel);
        if (queued >= 0) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(queued == 0 ? "队列空" : "队列 " + queued + " 个");
        }
        if (toner != -999) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(toner < 0 ? "墨粉未上报" : "墨粉 " + toner + "%");
        }
        if (drum != -999 && drum >= 0) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append("感光鼓 " + drum + "%");
        }
        return sb.toString();
    }

    /** 原因（中文），没有异常返回空串 */
    public String reasonText() {
        if (!reachable) return message != null && !message.isEmpty() ? message : "网络不通，检查 IP 和网络";
        String r = reasons == null ? "" : reasons.trim();
        if (r.isEmpty() || "none".equals(r)) {
            return message == null ? "" : message;
        }
        StringBuilder sb = new StringBuilder();
        for (String one : r.split(",")) {
            String p = one.trim();
            if (p.isEmpty() || "none".equals(p)) continue;
            if (sb.length() > 0) sb.append("、");
            sb.append(zh(p));
        }
        return sb.toString();
    }

    private static String zh(String r) {
        String k = r.toLowerCase();
        if (k.startsWith("toner-empty")) return "墨粉用尽";
        if (k.startsWith("toner-low")) return "墨粉不足";
        if (k.startsWith("media-empty")) return "缺纸";
        if (k.startsWith("media-jam")) return "卡纸";
        if (k.startsWith("cover-open") || k.startsWith("door-open")) return "盖板没关好";
        if (k.startsWith("offline-report")) return "打印机离线";
        if (k.startsWith("paused")) return "已暂停";
        if (k.startsWith("marker-supply-empty")) return "耗材用尽";
        if (k.startsWith("marker-supply-low")) return "耗材不足";
        if (k.startsWith("cups-") || k.startsWith("connecting-to-device")) return "正在连打印机";
        if (k.startsWith("none")) return "";
        return r;
    }

    // ---------------- CUPS / IPP ----------------

    private static PrinterStatus ipp(PrinterConfig cfg, int timeoutMs) {
        PrinterStatus s = new PrinterStatus();
        s.at = System.currentTimeMillis();
        s.channel = "NAS " + cfg.cupsHost + " · " + cfg.cupsQueue;
        HttpURLConnection conn = null;
        try {
            String url = "http://" + cfg.cupsHost + ":" + cfg.cupsPort + "/printers/" + cfg.cupsQueue;
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            body.write(new byte[]{0x01, 0x01});              // IPP 1.1
            body.write(new byte[]{0x00, 0x0B});              // Get-Printer-Attributes
            body.write(new byte[]{0x00, 0x00, 0x00, 0x01});  // request-id
            body.write(0x01);                                 // operation-attributes-tag
            attr(body, 0x47, "attributes-charset", "utf-8");
            attr(body, 0x48, "attributes-natural-language", "en");
            attr(body, 0x45, "printer-uri", cfg.cupsUri());
            body.write(0x03);                                 // end-of-attributes-tag

            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(Math.min(timeoutMs, 4000));
            conn.setReadTimeout(Math.min(timeoutMs, 6000));
            conn.setRequestProperty("Content-Type", "application/ipp");
            conn.setFixedLengthStreamingMode(body.size());
            OutputStream os = conn.getOutputStream();
            body.writeTo(os);
            os.flush();
            os.close();

            int code = conn.getResponseCode();
            if (code == 401 || code == 403) {
                s.message = "CUPS 拒绝访问（HTTP " + code + "），检查 allow @LOCAL";
                return s;
            }
            if (code != 200) {
                s.message = "CUPS 返回 HTTP " + code + "，检查队列名 " + cfg.cupsQueue;
                return s;
            }
            byte[] resp = readAll(conn.getInputStream());
            if (resp.length < 8) {
                s.message = "CUPS 回应太短";
                return s;
            }
            int status = ((resp[2] & 0xFF) << 8) | (resp[3] & 0xFF);
            if (status != 0) {
                s.message = "IPP 状态 0x" + Integer.toHexString(status);
                return s;
            }
            s.reachable = true;
            parse(resp, s);
            return s;
        } catch (Exception e) {
            s.message = "连不上 " + cfg.cupsHost + ":" + cfg.cupsPort
                    + "（" + e.getClass().getSimpleName() + "）";
            return s;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static void parse(byte[] d, PrinterStatus s) {
        Attrs a = new Attrs();
        String lastName = "";
        int i = 8;
        while (i < d.length) {
            int tag = d[i++] & 0xFF;
            if (tag == 0x03) break;
            if (tag >= 0x01 && tag <= 0x05) continue;
            if (i + 1 >= d.length) break;
            int nl = ((d[i] & 0xFF) << 8) | (d[i + 1] & 0xFF);
            i += 2;
            if (i + nl > d.length) break;
            String name = nl == 0 ? "" : new String(d, i, nl, java.nio.charset.Charset.forName("UTF-8"));
            i += nl;
            if (i + 1 >= d.length) break;
            int vl = ((d[i] & 0xFF) << 8) | (d[i + 1] & 0xFF);
            i += 2;
            if (i + vl > d.length) break;
            boolean integer = tag == 0x21 || tag == 0x22 || tag == 0x23;
            String val;
            if (integer) {
                long v = 0;
                for (int k = 0; k < vl && k < 4; k++) v = (v << 8) | (d[i + k] & 0xFF);
                val = String.valueOf(v);
            } else if (tag == 0x41) {
                val = null;
            } else if (tag == 0x31 || tag == 0x32 || tag == 0x33 || tag == 0x34
                    || tag == 0x35 || tag == 0x13 || tag == 0x12) {
                val = null;
            } else {
                val = new String(d, i, vl, java.nio.charset.Charset.forName("UTF-8"));
            }
            i += vl;
            if (name.isEmpty()) name = lastName; else lastName = name;
            if (val == null || name.isEmpty()) continue;
            a.add(name, val, integer);
        }
        s.state = (int) a.num("printer-state", -1);
        s.queued = (int) a.num("queued-job-count", -1);
        s.reasons = a.str("printer-state-reasons", "");
        s.message = a.str("printer-state-message", "");
        s.model = a.str("printer-info", "");
        if ("0".equals(a.str("printer-is-accepting-jobs", "1"))) {
            s.reasons = (s.reasons == null || s.reasons.isEmpty() || "none".equals(s.reasons))
                    ? "paused" : s.reasons + ",paused";
        }
        java.util.List<String> mn = a.strs("marker-names");
        java.util.List<Long> ml = a.nums("marker-levels");
        for (int k = 0; k < mn.size() && k < ml.size(); k++) {
            String n = mn.get(k).toLowerCase();
            int lv = (int) (long) ml.get(k);
            if (n.contains("toner") || n.contains("black")) {
                if (s.toner == -999) s.toner = lv;
            } else if (n.contains("drum") || n.contains("opc")) {
                if (s.drum == -999) s.drum = lv;
            }
        }
    }

    // ---------------- 直连 9100 ----------------

    private static PrinterStatus raw(PrinterConfig cfg, int timeoutMs) {
        PrinterStatus s = new PrinterStatus();
        s.at = System.currentTimeMillis();
        s.channel = "直连 " + cfg.netHost + ":" + cfg.netPort;
        Socket sock = new Socket();
        try {
            sock.connect(new InetSocketAddress(cfg.netHost, cfg.netPort), Math.min(timeoutMs, 3000));
            s.reachable = true;
            s.state = 3;   // 端口通了就算在线
            try {
                OutputStream os = sock.getOutputStream();
                os.write("\u001b%-12345X@PJL INFO STATUS\r\n\u001b%-12345X".getBytes("US-ASCII"));
                os.flush();
                sock.setSoTimeout(1200);
                byte[] buf = new byte[1024];
                int n = sock.getInputStream().read(buf);
                if (n > 0) {
                    // 面板文字是 UTF-8（老机器可能是 ASCII），统一按 UTF-8 解
                    String r = new String(buf, 0, n, "UTF-8");
                    String code = "";
                    int ci = r.indexOf("CODE=");
                    if (ci >= 0) {
                        int k = ci + 5;
                        StringBuilder sb = new StringBuilder();
                        while (k < r.length() && Character.isDigit(r.charAt(k))) sb.append(r.charAt(k++));
                        code = sb.toString();
                    }
                    boolean online = true;
                    int qi = r.indexOf("ONLINE=");
                    if (qi >= 0) {
                        String v = r.substring(qi + 7).trim().toUpperCase();
                        online = v.startsWith("TRUE");
                    }
                    String panel = "";
                    int di = r.indexOf("DISPLAY=");
                    if (di >= 0) {
                        String v = r.substring(di + 8);
                        int q1 = v.indexOf('"');
                        int q2 = v.lastIndexOf('"');
                        if (q1 >= 0 && q2 > q1) v = v.substring(q1 + 1, q2);
                        panel = v.trim();
                        if (panel.length() > 20) panel = panel.substring(0, 20);
                    }
                    s.panel = panel;
                    if (!online) {
                        s.state = 5;                    // 机器自己说不在线：要人管
                    } else if (!code.isEmpty() && code.startsWith("5")) {
                        s.state = 5;                    // 5xxxx = 需要人工处理
                    } else {
                        s.state = 3;                    // 1xxxx / 40000 休眠 等都算正常
                    }
                    if (s.state == 3 && panel.isEmpty() && !code.isEmpty() && !"40000".equals(code)) {
                        s.panel = "";                   // 没有面板文字就不显示码
                    }
                }
            } catch (Exception ignore) {
                // 单向端口，读不到就只报“在线”
            }
            return s;
        } catch (Exception e) {
            s.message = "连不上 " + cfg.netHost + ":" + cfg.netPort + "（" + e.getClass().getSimpleName() + "）";
            return s;
        } finally {
            try { sock.close(); } catch (Exception ignore) {}
        }
    }

    // ---------------- 工具 ----------------

    /** IPP 属性表：同名属性（1setOf）按出现顺序累积 */
    private static final class Attrs {
        final java.util.List<String> names = new ArrayList<>();
        final java.util.List<String> values = new ArrayList<>();
        final java.util.List<Boolean> ints = new ArrayList<>();

        void add(String name, String value, boolean integer) {
            names.add(name);
            values.add(value);
            ints.add(integer);
        }

        long num(String key, long def) {
            for (int i = 0; i < names.size(); i++) {
                if (names.get(i).equals(key) && ints.get(i)) {
                    try { return Long.parseLong(values.get(i)); } catch (Exception e) { return def; }
                }
            }
            return def;
        }

        java.util.List<Long> nums(String key) {
            java.util.List<Long> out = new ArrayList<>();
            for (int i = 0; i < names.size(); i++) {
                if (names.get(i).equals(key) && ints.get(i)) {
                    try { out.add(Long.parseLong(values.get(i))); } catch (Exception ignore) {}
                }
            }
            return out;
        }

        String str(String key, String def) {
            for (int i = 0; i < names.size(); i++) {
                if (names.get(i).equals(key) && !ints.get(i)) return values.get(i);
            }
            return def;
        }

        java.util.List<String> strs(String key) {
            java.util.List<String> out = new ArrayList<>();
            for (int i = 0; i < names.size(); i++) {
                if (names.get(i).equals(key) && !ints.get(i)) out.add(values.get(i));
            }
            return out;
        }
    }

    private static void attr(ByteArrayOutputStream b, int tag, String name, String value) throws Exception {
        b.write(tag);
        byte[] n = name.getBytes("UTF-8");
        b.write((n.length >> 8) & 0xFF);
        b.write(n.length & 0xFF);
        b.write(n);
        byte[] v = value.getBytes("UTF-8");
        b.write((v.length >> 8) & 0xFF);
        b.write(v.length & 0xFF);
        b.write(v);
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toByteArray();
    }
}
