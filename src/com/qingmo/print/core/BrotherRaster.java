package com.qingmo.print.core;

import android.graphics.Bitmap;

/**
 * 把页面位图变成 Brother 打印机认的光栅作业。
 * 位序：0=白，1=黑（与 brlaser / CUPS 1bpp 一致）。
 */
public final class BrotherRaster {

    private BrotherRaster() {}

    public interface Progress {
        void onPage(int done, int total);
    }

    /**
     * @param dpi 300 或 600（M7605D 上限 600x600）
     */
    public static byte[] build(PageComposer.Pager pager, int dpi, String paper,
                               boolean duplex, int copies, Progress cb) {
        int use = dpi >= 600 ? 600 : 300;
        BrRaster raster = new BrRaster("Qingmo");
        BrRaster.PageParams p = new BrRaster.PageParams();
        p.copies = Math.max(1, copies);
        p.resolution = use;
        p.duplex = duplex;
        p.economode = false;
        p.sourcetray = "AUTO";
        p.mediatype = "PLAIN";
        p.papersize = paper == null ? "A4" : paper;

        int total = pager.pageCount();
        for (int i = 0; i < total; i++) {
            Bitmap bm = pager.render(i, use);
            byte[][] lines = toLines(bm);
            bm.recycle();
            raster.encodePage(p, lines);
            if (cb != null) cb.onPage(i + 1, total);
        }
        return raster.toByteArray();
    }

    /** 位图 → 每行 (w+7)/8 字节，1bpp，MSB 在左 */
    public static byte[][] toLines(Bitmap bm) {
        int w = bm.getWidth();
        int h = bm.getHeight();
        int bytesPerLine = (w + 7) / 8;
        byte[][] out = new byte[h][bytesPerLine];
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            bm.getPixels(row, 0, w, 0, y, w, 1);
            byte[] line = out[y];
            for (int x = 0; x < w; x++) {
                int c = row[x];
                int r = (c >> 16) & 0xFF;
                int g = (c >> 8) & 0xFF;
                int b = c & 0xFF;
                // 亮度 < 128 判为黑
                int lum = (r * 299 + g * 587 + b * 114) / 1000;
                if (lum < 128) {
                    line[x >> 3] |= (byte) (0x80 >> (x & 7));
                }
            }
        }
        return out;
    }
}
