package com.qingmo.print.core;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * raw 9100 发送：发给路由器上的 p910nd，它原样灌给 USB 打印机。
 * 路由器的活只是转发，不渲染，所以最破的路由器也扛得住。
 */
public final class RawPrinter {

    public static class Result {
        public boolean ok;
        public String message;
        public Result(boolean ok, String msg) { this.ok = ok; this.message = msg; }
    }

    private RawPrinter() {}

    public static Result send(String host, int port, byte[] data, int timeoutMs) {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(host, port), 5000);
            s.setSoTimeout(timeoutMs);
            OutputStream os = s.getOutputStream();
            int chunk = 32 * 1024;
            int off = 0;
            while (off < data.length) {
                int n = Math.min(chunk, data.length - off);
                os.write(data, off, n);
                off += n;
            }
            os.flush();
            // 等打印机接收完，避免过早断开被丢掉尾部
            try { Thread.sleep(600); } catch (InterruptedException ignored) {}
            return new Result(true, "已发送 " + (data.length / 1024) + " KB，打印机应该开始动了");
        } catch (Exception e) {
            String m = e.getMessage();
            return new Result(false, "连不上 " + host + ":" + port
                    + (m == null ? "" : "（" + m + "）")
                    + "\n检查路由器是否开了打印服务器（raw/9100）");
        } finally {
            try { s.close(); } catch (Exception ignored) {}
        }
    }
}
