package com.qingmo.print.core;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * USB OTG 打印通道。
 * 支持标准打印机类（PCL/PS/ESC-POS/TSPL）直发。
 * 注意：联想 M7605D 属于 GDI 主机型打印机，接收私有光栅流，
 * 标准 PCL/PS 数据它不认——这条通道对它只能"识别设备"，发不了稿。
 */
public final class UsbPrinter {

    public static final String ACTION_USB_PERMISSION = "com.qingmo.print.USB_PERMISSION";

    public static class Device {
        public UsbDevice dev;
        public String label;
        public boolean isPrinterClass;
    }

    public static UsbManager mgr(Context c) {
        return (UsbManager) c.getSystemService(Context.USB_SERVICE);
    }

    /** 列出当前插着的 USB 设备（优先打印机类） */
    public static List<Device> list(Context c) {
        List<Device> out = new ArrayList<>();
        UsbManager m = mgr(c);
        if (m == null) return out;
        HashMap<String, UsbDevice> all = m.getDeviceList();
        for (UsbDevice d : all.values()) {
            Device x = new Device();
            x.dev = d;
            x.label = describe(d);
            x.isPrinterClass = false;
            for (int i = 0; i < d.getInterfaceCount(); i++) {
                if (d.getInterface(i).getInterfaceClass() == UsbConstants.USB_CLASS_PRINTER) {
                    x.isPrinterClass = true;
                }
            }
            out.add(x);
        }
        // 打印机类排前面
        out.sort((a, b) -> Boolean.compare(b.isPrinterClass, a.isPrinterClass));
        return out;
    }

    public static String describe(UsbDevice d) {
        String name = vendorName(d.getVendorId());
        return name + " " + d.getProductName() + "  (" + hex(d.getVendorId()) + ":" + hex(d.getProductId()) + ")";
    }

    public static String vendorName(int vid) {
        switch (vid) {
            case 0x17ef: return "Lenovo";
            case 0x04b8: return "Epson";
            case 0x03f0: return "HP";
            case 0x04a9: return "Canon";
            case 0x04f9: return "Brother";
            case 0x0483: return "STMicro";
            case 0x1fc9: return "Xprinter";
            case 0x0fe6: return "ICS";
            case 0x0416: return "Winbond";
            case 0x28e9: return "Gainscha";
            case 0x1504: return "HPRT";
            default: return "未知";
        }
    }

    private static String hex(int v) { return String.format("%04X", v); }

    public static boolean hasPermission(Context c, UsbDevice d) {
        UsbManager m = mgr(c);
        return m != null && m.hasPermission(d);
    }

    public static void requestPermission(Context c, UsbDevice d) {
        UsbManager m = mgr(c);
        if (m == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 0,
                new Intent(ACTION_USB_PERMISSION).setPackage(c.getPackageName()),
                PendingIntent.FLAG_MUTABLE);
        m.requestPermission(d, pi);
    }

    public static class Port {
        public UsbDeviceConnection conn;
        public UsbEndpoint out;
        public UsbInterface itf;
    }

    /** 打开打印机 bulk OUT 端点；失败返回 null */
    public static Port open(Context c, UsbDevice d) {
        UsbManager m = mgr(c);
        if (m == null || !m.hasPermission(d)) return null;
        for (int i = 0; i < d.getInterfaceCount(); i++) {
            UsbInterface itf = d.getInterface(i);
            UsbEndpoint epOut = null;
            for (int j = 0; j < itf.getEndpointCount(); j++) {
                UsbEndpoint ep = itf.getEndpoint(j);
                if (ep.getType() == UsbConstants.USB_ENDPOINT_XFER_BULK
                        && ep.getDirection() == UsbConstants.USB_DIR_OUT) {
                    epOut = ep;
                    break;
                }
            }
            if (epOut == null && itf.getInterfaceClass() != UsbConstants.USB_CLASS_PRINTER) continue;
            if (epOut == null && itf.getEndpointCount() > 0) {
                // 有些机型不给 class 信息，退化为第一个 OUT 端点
                for (int j = 0; j < itf.getEndpointCount(); j++) {
                    if (itf.getEndpoint(j).getDirection() == UsbConstants.USB_DIR_OUT) {
                        epOut = itf.getEndpoint(j);
                        break;
                    }
                }
            }
            if (epOut == null) continue;
            UsbDeviceConnection conn = m.openDevice(d);
            if (conn == null) continue;
            if (!conn.claimInterface(itf, true)) {
                conn.close();
                continue;
            }
            Port p = new Port();
            p.conn = conn;
            p.out = epOut;
            p.itf = itf;
            return p;
        }
        return null;
    }

    public static void close(Port p) {
        if (p == null) return;
        try { p.conn.releaseInterface(p.itf); } catch (Throwable ignored) {}
        try { p.conn.close(); } catch (Throwable ignored) {}
    }

    /** 整包顺序写入，返回写入字节数 */
    public static int write(Context c, Port p, byte[] data, int timeoutMs) {
        if (p == null || data == null) return -1;
        int total = 0;
        int off = 0;
        int chunk = 16 * 1024;
        while (off < data.length) {
            int n = Math.min(chunk, data.length - off);
            int sent = p.conn.bulkTransfer(p.out, data, off, n, timeoutMs);
            if (sent < 0) return total > 0 ? total : -1;
            off += n;
            total += n;
        }
        return total;
    }
}
