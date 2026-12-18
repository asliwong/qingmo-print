package com.qingmo.print.core;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * 走家里的 CUPS（飞牛 NAS / 旧电脑 / 树莓派）打印。
 * 用标准 IPP Print-Job，把 A4 PDF 发过去，由 CUPS 用联想官方 Linux 驱动出纸。
 * 这是 M7605D 这类 GDI 机型唯一稳妥的"手机端出纸"路径。
 */
public final class CupsPrinter {

    public static class Result {
        public boolean ok;
        public String message;
        Result(boolean ok, String msg) { this.ok = ok; this.message = msg; }
        public static Result ok(String m) { return new Result(true, m); }
        public static Result fail(String m) { return new Result(false, m); }
    }

    private CupsPrinter() {}

    /** 把已经编码好的兄弟光栅（PJL/PCL）原样交给 CUPS 的 raw 队列，由它转发到打印机 */
    public static Result printRaw(PrinterConfig cfg, byte[] raster, String jobName, int timeoutMs) {
        return send(cfg, raster, "application/octet-stream", jobName, timeoutMs);
    }

    public static Result printPdf(PrinterConfig cfg, byte[] pdf, String jobName, int timeoutMs) {
        return send(cfg, pdf, "application/pdf", jobName, timeoutMs);
    }

    private static Result send(PrinterConfig cfg, byte[] data, String format,
                               String jobName, int timeoutMs) {
        HttpURLConnection conn = null;
        try {
            String url = "http://" + cfg.cupsHost + ":" + cfg.cupsPort + "/printers/" + cfg.cupsQueue;
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            // --- IPP 头 ---
            body.write(new byte[]{0x01, 0x01});               // version 1.1
            body.write(new byte[]{0x00, 0x02});               // Print-Job
            body.write(new byte[]{0x00, 0x00, 0x00, 0x01});   // request-id
            body.write(0x01);                                  // operation-attributes-tag
            attr(body, 0x47, "attributes-charset", "utf-8");
            attr(body, 0x48, "attributes-natural-language", "en");
            attr(body, 0x45, "printer-uri", "ipp://" + cfg.cupsHost + ":" + cfg.cupsPort
                    + "/printers/" + cfg.cupsQueue);
            attr(body, 0x42, "requesting-user-name", cfg.cupsUser == null || cfg.cupsUser.isEmpty()
                    ? "qingmo" : cfg.cupsUser);
            attr(body, 0x42, "job-name", jobName == null ? "qingmo-job" : jobName);
            attr(body, 0x49, "document-format", format);
            if ("application/pdf".equals(format)) {
                body.write(0x02);                              // job-attributes-tag
                attrInt(body, "copies", Math.max(1, cfg.copies));
                attr(body, 0x44, "sides", cfg.duplex ? "two-sided-long-edge" : "one-sided");
            }
            body.write(0x03);                                  // end-of-attributes-tag
            body.write(data);

            URL u = new URL(url);
            conn = (HttpURLConnection) u.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(Math.min(timeoutMs, 8000));
            conn.setReadTimeout(timeoutMs);
            conn.setRequestProperty("Content-Type", "application/ipp");
            conn.setFixedLengthStreamingMode(body.size());
            OutputStream os = conn.getOutputStream();
            body.writeTo(os);
            os.flush();
            os.close();

            int code = conn.getResponseCode();
            if (code == 401 || code == 403) {
                return Result.fail("CUPS 要求认证（" + code + "）：请在 NAS 上把打印队列设为匿名可打印");
            }
            if (code != 200) {
                return Result.fail("CUPS 返回 HTTP " + code + "，检查队列名是否叫 " + cfg.cupsQueue);
            }
            InputStream in = conn.getInputStream();
            byte[] resp = readAll(in);
            in.close();
            if (resp.length >= 4) {
                int status = ((resp[2] & 0xFF) << 8) | (resp[3] & 0xFF);
                if (status == 0) return Result.ok("已提交到打印队列");
                return Result.fail("IPP 状态码 0x" + Integer.toHexString(status)
                        + (status == 0x406 ? "（队列不存在）" : ""));
            }
            return Result.ok("已提交");
        } catch (Exception e) {
            return Result.fail("连不上打印服务：" + e.getClass().getSimpleName()
                    + (e.getMessage() == null ? "" : " " + e.getMessage()));
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** 简化探测：取打印机属性，确认地址和队列是否可用 */
    public static Result probe(PrinterConfig cfg) {
        HttpURLConnection conn = null;
        try {
            String url = "http://" + cfg.cupsHost + ":" + cfg.cupsPort + "/printers/" + cfg.cupsQueue;
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            body.write(new byte[]{0x01, 0x01});
            body.write(new byte[]{0x00, 0x0B});               // Get-Printer-Attributes
            body.write(new byte[]{0x00, 0x00, 0x00, 0x01});
            body.write(0x01);
            attr(body, 0x47, "attributes-charset", "utf-8");
            attr(body, 0x48, "attributes-natural-language", "en");
            attr(body, 0x45, "printer-uri", "ipp://" + cfg.cupsHost + ":" + cfg.cupsPort
                    + "/printers/" + cfg.cupsQueue);
            body.write(0x03);

            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(6000);
            conn.setRequestProperty("Content-Type", "application/ipp");
            conn.setFixedLengthStreamingMode(body.size());
            OutputStream os = conn.getOutputStream();
            body.writeTo(os);
            os.close();
            if (conn.getResponseCode() != 200) return Result.fail("HTTP " + conn.getResponseCode());
            byte[] resp = readAll(conn.getInputStream());
            int status = resp.length >= 4 ? (((resp[2] & 0xFF) << 8) | (resp[3] & 0xFF)) : -1;
            if (status == 0) return Result.ok("打印机在线，可以打印");
            return Result.fail("IPP 状态 0x" + Integer.toHexString(status) + "（检查队列名）");
        } catch (Exception e) {
            return Result.fail("连不上：" + e.getClass().getSimpleName());
        } finally {
            if (conn != null) conn.disconnect();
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

    private static void attrInt(ByteArrayOutputStream b, String name, int v) throws Exception {
        b.write(0x21);
        byte[] n = name.getBytes("UTF-8");
        b.write((n.length >> 8) & 0xFF);
        b.write(n.length & 0xFF);
        b.write(n);
        b.write(0x00); b.write(0x04);
        b.write((v >> 24) & 0xFF); b.write((v >> 16) & 0xFF);
        b.write((v >> 8) & 0xFF); b.write(v & 0xFF);
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toByteArray();
    }
}
