package com.qingmo.print.core;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 纯 Java 复刻 brlaser (GPLv2, Peter De Wachter) 的 Brother PCL 光栅编码。
 * 无 Android 依赖，可在 JVM 上跑单测对比字节。
 */
public final class BrRaster {

    public static class PageParams {
        public int copies = 1;
        public int resolution = 600;
        public boolean duplex = false;
        public boolean economode = false;
        public String sourcetray = "AUTO";
        public String mediatype = "PLAIN";
        public String papersize = "A4";
    }

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private int pages = 0;
    private PageParams cur = emptyParams();
    private String jobName;

    private static PageParams emptyParams() {
        PageParams p = new PageParams();
        p.copies = 0;
        p.resolution = 0;
        p.sourcetray = "";
        p.mediatype = "";
        p.papersize = "";
        return p;
    }

    public BrRaster(String jobName) {
        String s = jobName == null ? "qingmo" : jobName;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c < 32 || c >= 127 || c == '"' || c == '\\' ? ' ' : c);
        }
        this.jobName = b.toString();
    }

    public byte[] toByteArray() {
        if (pages != 0) endJob();
        return out.toByteArray();
    }

    private void beginJob() {
        for (int i = 0; i < 128; i++) out.write(0);
        put("\033%-12345X@PJL\n");
        put("@PJL JOB NAME=\"" + jobName + "\"\n");
    }

    private void endJob() {
        put("\033%-12345X@PJL\n");
        put("@PJL EOJ NAME=\"" + jobName + "\"\n");
        put("\033%-12345X\n");
    }

    private void writePageHeader() {
        put("\033%-12345X@PJL\n");
        if (cur.resolution != 1200) {
            put("@PJL SET RAS1200MODE = FALSE\n");
            put("@PJL SET RESOLUTION = " + cur.resolution + "\n");
        } else {
            put("@PJL SET RAS1200MODE = TRUE\n");
            put("@PJL SET RESOLUTION = 600\n");
        }
        put("@PJL SET ECONOMODE = " + (cur.economode ? "ON" : "OFF") + "\n");
        put("@PJL SET SOURCETRAY = " + cur.sourcetray + "\n");
        put("@PJL SET MEDIATYPE = " + cur.mediatype + "\n");
        put("@PJL SET PAPER = " + cur.papersize + "\n");
        put("@PJL SET PAGEPROTECT = AUTO\n");
        put("@PJL SET ORIENTATION = PORTRAIT\n");
        put("@PJL ENTER LANGUAGE = PCL\n");
        put("\033E");
        put("\033&l" + Math.max(1, cur.copies) + "X");
        if (cur.duplex) put("\033&l2S");
    }

    /** lines: 每行 bytesPerLine 字节，1bpp，MSB 在前 */
    public void encodePage(PageParams p, byte[][] lines) {
        if (pages == 0) beginJob();
        pages++;
        if (!same(p, cur)) {
            cur = copy(p);
            writePageHeader();
        }
        int n = lines.length;
        if (n == 0) return;
        int linesize = lines[0].length;

        byte[] line = lines[0].clone();
        byte[] reference = new byte[linesize];
        List<byte[]> block = new ArrayList<>();
        int blockBytes = 0;

        block.add(encodeLine(line));
        blockBytes += block.get(block.size() - 1).length;
        System.arraycopy(line, 0, reference, 0, linesize);

        put("\033*b1030m");

        final int linesPerBand = 64;

        for (int i = 1; i < n; i++) {
            System.arraycopy(lines[i], 0, line, 0, linesize);
            byte[] encoded;
            if (i % linesPerBand == 0) {
                blockBytes = flush(block, blockBytes);
                encoded = encodeLine(line);
            } else {
                encoded = encodeLine(line, reference);
                if (!(blockBytes + encoded.length < 16350)) {
                    blockBytes = flush(block, blockBytes);
                    encoded = encodeLine(line);
                }
            }
            block.add(encoded);
            blockBytes += encoded.length;
            byte[] t = reference;
            reference = line;
            line = t;
        }
        flush(block, blockBytes);
        put("1030M\f");
    }

    private int flush(List<byte[]> block, int blockBytes) {
        if (blockBytes == 0) return 0;
        put((blockBytes + 2) + "w");
        out.write(0);
        out.write(block.size());
        for (byte[] l : block) out.write(l, 0, l.length);
        block.clear();
        return 0;
    }

    private static boolean same(PageParams a, PageParams b) {
        return a.copies == b.copies && a.resolution == b.resolution
                && a.duplex == b.duplex && a.economode == b.economode
                && a.sourcetray.equals(b.sourcetray)
                && a.mediatype.equals(b.mediatype)
                && a.papersize.equals(b.papersize);
    }

    private static PageParams copy(PageParams p) {
        PageParams q = new PageParams();
        q.copies = p.copies;
        q.resolution = p.resolution;
        q.duplex = p.duplex;
        q.economode = p.economode;
        q.sourcetray = p.sourcetray;
        q.mediatype = p.mediatype;
        q.papersize = p.papersize;
        return q;
    }

    // ---------------- 行编码 ----------------

    public static byte[] encodeLine(byte[] line) {
        if (allZero(line)) return new byte[]{(byte) 0xFF};
        ByteArrayOutputStream b = new ByteArrayOutputStream(line.length + 16);
        b.write(1);
        writeSubstitute(0, line, 0, line.length, b);
        return b.toByteArray();
    }

    public static byte[] encodeLine(byte[] line, byte[] reference) {
        if (allZero(line)) return new byte[]{(byte) 0xFF};
        ByteArrayOutputStream b = new ByteArrayOutputStream(line.length + 16);
        b.write(0);
        int numEdits = 0;

        int lineEnd = line.length;
        while (lineEnd > 0 && line[lineEnd - 1] == reference[lineEnd - 1]) lineEnd--;

        int li = 0, ri = 0;
        while (true) {
            int offset = 0;
            while (li < lineEnd && line[li] == reference[ri]) { li++; ri++; offset++; }
            if (li >= lineEnd) break;

            numEdits++;
            if (numEdits == 254) {
                writeSubstitute(offset, line, li, lineEnd, b);
                break;
            }

            int s = substituteLength(line, li, lineEnd, reference, ri);
            if (s > 0) {
                writeSubstitute(offset, line, li, li + s, b);
                li += s;
                ri += s;
            } else {
                int r = repeatLength(line, li, lineEnd);
                if (r < 2) r = 2;
                if (li + r > lineEnd) r = lineEnd - li;
                writeRepeat(offset, r, line[li] & 0xFF, b);
                li += r;
                ri += r;
            }
        }
        byte[] res = b.toByteArray();
        res[0] = (byte) numEdits;
        return res;
    }

    private static int substituteLength(byte[] line, int first1, int last1,
                                        byte[] ref, int first2) {
        if (first1 < last1) {
            int it1 = first1, it2 = first2;
            int next1 = first1 + 1;
            int prev1 = first1;
            while (next1 < last1) {
                int n2 = it2 + 1;
                boolean a = line[it1] == ref[it2] && n2 < ref.length && line[next1] == ref[n2];
                if (a) return it1 - first1;
                if (line[it1] == line[next1] && line[it1] == line[prev1]) return prev1 - first1;
                prev1 = it1;
                it1 = next1;
                it2 = n2;
                next1++;
            }
        }
        return last1 - first1;
    }

    private static int repeatLength(byte[] line, int first, int last) {
        if (first < last) {
            int k = line[first];
            int i = first + 1;
            while (i < last && line[i] == k) i++;
            return i - first;
        }
        return 0;
    }

    private static void writeOverflow(int value, ByteArrayOutputStream out) {
        if (value >= 0) {
            if (value < 255) {
                out.write(value);
            } else {
                for (int i = 0; i < value / 255; i++) out.write(255);
                out.write(value % 255);
            }
        }
    }

    private static void writeSubstitute(int offset, byte[] data, int from, int to,
                                        ByteArrayOutputStream out) {
        int count = (to - from) - 1;
        int offsetLow = Math.min(offset, 15);
        int countLow = Math.min(count, 7);
        out.write(((offsetLow << 3) | countLow) & 0xFF);
        writeOverflow(offset - 15, out);
        writeOverflow(count - 7, out);
        out.write(data, from, to - from);
    }

    private static void writeRepeat(int offset, int count, int value,
                                    ByteArrayOutputStream out) {
        count -= 2;
        int offsetLow = Math.min(offset, 3);
        int countLow = Math.min(count, 31);
        out.write((128 | (offsetLow << 5) | countLow) & 0xFF);
        writeOverflow(offset - 3, out);
        writeOverflow(count - 31, out);
        out.write(value & 0xFF);
    }

    private static boolean allZero(byte[] b) {
        for (byte x : b) if (x != 0) return false;
        return true;
    }

    private void put(String s) {
        byte[] b;
        try { b = s.getBytes("ISO-8859-1"); } catch (Exception e) { b = s.getBytes(); }
        out.write(b, 0, b.length);
    }
}
