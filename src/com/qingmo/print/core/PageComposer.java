package com.qingmo.print.core;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import android.text.Layout;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;

import java.io.File;
import java.util.List;

/**
 * 排版引擎：把富文本 / 图片 / PDF 排成 A4、A5 页面。
 * 按页渲染（不一次性生成全部位图），避免大文档 OOM。
 */
public final class PageComposer {

    public static final int A4 = 0, A5 = 1;

    public static int paperWidthMm(int paper) { return paper == A5 ? 148 : 210; }
    public static int paperHeightMm(int paper) { return paper == A5 ? 210 : 297; }

    public static int mm2px(double mm, int dpi) { return (int) Math.round(mm / 25.4 * dpi); }

    public interface Pager {
        int pageCount();
        Bitmap render(int index, int dpi);
        void close();
    }

    // ---------------- 文本 ----------------

    public static Pager text(final Spanned text, final int paper, final int marginMm,
                             final float basePt, final float lineMul) {
        final int refDpi = 200;
        final int pw = mm2px(paperWidthMm(paper), refDpi);
        final int ph = mm2px(paperHeightMm(paper), refDpi);
        final int margin = mm2px(marginMm, refDpi);
        final int contentW = pw - margin * 2;
        final int contentH = ph - margin * 2;

        final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(Color.BLACK);
        tp.setTextSize(basePt * refDpi / 72f);
        tp.setSubpixelText(true);

        final StaticLayout layout = StaticLayout.Builder
                .obtain(text, 0, text.length(), tp, contentW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0, lineMul)
                .setIncludePad(false)
                .build();

        // 预先切好每页的行区间
        final int total = layout.getLineCount();
        final java.util.ArrayList<int[]> pages = new java.util.ArrayList<>();
        int start = 0;
        while (start < total) {
            float top = layout.getLineTop(start);
            int end = start;
            while (end < total && layout.getLineBottom(end) - top <= contentH) end++;
            if (end == start) end = start + 1;
            pages.add(new int[]{start, end});
            start = end;
        }
        if (pages.isEmpty()) pages.add(new int[]{0, 0});

        return new Pager() {
            @Override public int pageCount() { return pages.size(); }

            @Override public Bitmap render(int index, int dpi) {
                float k = dpi / (float) refDpi;
                int w = Math.round(pw * k), h = Math.round(ph * k);
                Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(bm);
                c.drawColor(Color.WHITE);
                int[] r = pages.get(Math.min(index, pages.size() - 1));
                c.save();
                c.clipRect(margin * k, margin * k, (pw - margin) * k, (ph - margin) * k);
                c.scale(k, k);
                c.translate(margin, margin - layout.getLineTop(r[0]));
                layout.draw(c);
                c.restore();
                return bm;
            }

            @Override public void close() {}
        };
    }

    // ---------------- 图片 ----------------

    public static Pager images(final List<Bitmap> imgs, final int paper, final int marginMm) {
        final int refDpi = 200;
        final int pw = mm2px(paperWidthMm(paper), refDpi);
        final int ph = mm2px(paperHeightMm(paper), refDpi);
        final int margin = mm2px(marginMm, refDpi);
        final int contentW = pw - margin * 2, contentH = ph - margin * 2;

        return new Pager() {
            @Override public int pageCount() { return Math.max(1, imgs.size()); }

            @Override public Bitmap render(int index, int dpi) {
                float k = dpi / (float) refDpi;
                int w = Math.round(pw * k), h = Math.round(ph * k);
                Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(bm);
                c.drawColor(Color.WHITE);
                if (imgs.isEmpty()) return bm;
                Bitmap src = imgs.get(Math.min(index, imgs.size() - 1));
                if (src == null) return bm;
                float s = Math.min(contentW * k / src.getWidth(), contentH * k / src.getHeight());
                float dw = src.getWidth() * s, dh = src.getHeight() * s;
                float left = (w - dw) / 2f, top = (h - dh) / 2f;
                Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
                c.drawBitmap(src, null, new RectF(left, top, left + dw, top + dh), p);
                return bm;
            }

            @Override public void close() {}
        };
    }

    // ---------------- PDF ----------------

    public static Pager pdf(final File file) throws Exception {
        final ParcelFileDescriptor fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
        final PdfRenderer renderer = new PdfRenderer(fd);
        final int count = renderer.getPageCount();
        final int refDpi = 200;

        return new Pager() {
            @Override public int pageCount() { return Math.max(1, count); }

            @Override public Bitmap render(int index, int dpi) {
                if (count == 0) {
                    Bitmap bm = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
                    new Canvas(bm).drawColor(Color.WHITE);
                    return bm;
                }
                PdfRenderer.Page page = renderer.openPage(Math.min(index, count - 1));
                float scale = dpi / 72f;
                int w = Math.max(1, Math.round(page.getWidth() * scale));
                int h = Math.max(1, Math.round(page.getHeight() * scale));
                Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(bm);
                c.drawColor(Color.WHITE);
                page.render(bm, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT);
                page.close();
                return bm;
            }

            @Override public void close() {
                try { renderer.close(); } catch (Throwable ignored) {}
                try { fd.close(); } catch (Throwable ignored) {}
            }
        };
    }

    public static Rect fit(Rect src, int w, int h) {
        return src;
    }
}
