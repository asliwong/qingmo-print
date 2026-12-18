package com.qingmo.print.core;

import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** 把已经生成好的 PDF 交给系统打印框架 */
public class PdfPrintAdapter extends PrintDocumentAdapter {

    private final File pdf;
    private int pageCount = 1;
    private PrintAttributes attrs;

    public PdfPrintAdapter(File pdf, int pageCount) {
        this.pdf = pdf;
        this.pageCount = pageCount;
    }

    @Override
    public void onLayout(PrintAttributes oldAttrs, PrintAttributes newAttrs,
                         CancellationSignal signal, LayoutResultCallback callback, Bundle extras) {
        attrs = newAttrs;
        boolean changed = oldAttrs != null && !oldAttrs.equals(newAttrs);
        PrintDocumentInfo info = new PrintDocumentInfo.Builder(pdf.getName())
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(pageCount)
                .build();
        if (changed) {
            callback.onLayoutFinished(info, true);
        } else {
            callback.onLayoutFinished(info, false);
        }
    }

    @Override
    public void onWrite(PageRange[] pages, ParcelFileDescriptor dest,
                        CancellationSignal signal, WriteResultCallback callback) {
        InputStream in = null;
        OutputStream out = null;
        try {
            in = new FileInputStream(pdf);
            out = new FileOutputStream(dest.getFileDescriptor());
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                if (signal != null && signal.isCanceled()) return;
                out.write(buf, 0, n);
            }
            callback.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
        } catch (Exception e) {
            callback.onWriteFailed(e.getMessage());
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) {}
            try { if (out != null) out.close(); } catch (Exception ignored) {}
        }
    }
}
