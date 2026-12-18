package com.qingmo.print.core;

import android.graphics.Bitmap;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** 手工写 PDF（每页 DCTDecode 图），页面尺寸取真实 A4/A5，不引第三方库。 */
public final class PdfExporter {

    private PdfExporter() {}

    public static void export(PageComposer.Pager pager, int paper, File outFile,
                              int dpi, int quality) throws IOException {
        double pwPt = paper == PageComposer.A5 ? 419.53 : 595.28;
        double phPt = paper == PageComposer.A5 ? 595.28 : 841.89;

        int n = pager.pageCount();
        List<byte[]> jpegs = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Bitmap bm = pager.render(i, dpi);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            bm.compress(Bitmap.CompressFormat.JPEG, quality, bos);
            jpegs.add(bos.toByteArray());
            bm.recycle();
        }

        List<byte[]> objs = new ArrayList<>();
        objs.add(bytes("<< /Type /Catalog /Pages 2 0 R >>"));
        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < n; i++) kids.append(3 + i * 3).append(" 0 R ");
        objs.add(bytes("<< /Type /Pages /Kids [" + kids + "] /Count " + n + " >>"));

        String pw = trim(pwPt), ph = trim(phPt);
        int iw = (int) Math.round(pwPt * dpi / 72.0);
        int ih = (int) Math.round(phPt * dpi / 72.0);

        for (int i = 0; i < n; i++) {
            int pageObj = 3 + i * 3, contentObj = pageObj + 1, imgObj = pageObj + 2;
            objs.add(bytes("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + pw + " " + ph + "] "
                    + "/Resources << /XObject << /Im0 " + imgObj + " 0 R >> >> "
                    + "/Contents " + contentObj + " 0 R >>"));
            String content = "q\n" + pw + " 0 0 " + ph + " 0 0 cm\n/Im0 Do\nQ\n";
            objs.add(bytes("<< /Length " + content.getBytes("ISO-8859-1").length
                    + " >>\nstream\n" + content + "endstream"));
            byte[] img = jpegs.get(i);
            objs.add(raw("<< /Type /XObject /Subtype /Image /Width " + iw + " /Height " + ih
                    + " /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length "
                    + img.length + " >>\nstream\n", img, bytes("\nendstream")));
        }

        FileOutputStream fo = new FileOutputStream(outFile);
        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        pdf.write(bytes("%PDF-1.4\n%\u00e2\u00e3\u00cf\u00d3\n"));
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objs.size(); i++) {
            offsets.add(pdf.size());
            pdf.write(bytes((i + 1) + " 0 obj\n"));
            pdf.write(objs.get(i));
            pdf.write(bytes("\nendobj\n"));
        }
        int xref = pdf.size();
        pdf.write(bytes("xref\n0 " + (objs.size() + 1) + "\n"));
        pdf.write(bytes("0000000000 65535 f \n"));
        for (int off : offsets) {
            pdf.write(bytes(String.format("%010d 00000 n \n", off)));
        }
        pdf.write(bytes("trailer\n<< /Size " + (objs.size() + 1) + " /Root 1 0 R >>\nstartxref\n"
                + xref + "\n%%EOF\n"));
        pdf.writeTo(fo);
        fo.close();
    }

    private static String trim(double d) {
        if (Math.abs(d - Math.round(d)) < 0.01) return String.valueOf(Math.round(d));
        return String.format(java.util.Locale.US, "%.2f", d);
    }

    private static byte[] bytes(String s) {
        try { return s.getBytes("ISO-8859-1"); } catch (Exception e) { return s.getBytes(); }
    }

    private static byte[] raw(String head, byte[] body, byte[] tail) {
        byte[] h = bytes(head);
        byte[] out = new byte[h.length + body.length + tail.length];
        System.arraycopy(h, 0, out, 0, h.length);
        System.arraycopy(body, 0, out, h.length, body.length);
        System.arraycopy(tail, 0, out, h.length + body.length, tail.length);
        return out;
    }
}
