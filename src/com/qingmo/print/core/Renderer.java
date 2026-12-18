package com.qingmo.print.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.text.Html;
import android.text.Spanned;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** 统一入口：Doc → 可分页渲染的 Pager */
public final class Renderer {

    private Renderer() {}

    public static PageComposer.Pager pager(Context c, Doc d, int paper, int marginMm) throws Exception {
        if ("image".equals(d.kind)) {
            List<Bitmap> bmps = new ArrayList<>();
            Bitmap b = decode(d.path);
            if (b != null) bmps.add(b);
            return PageComposer.images(bmps, paper, Math.max(marginMm, 5));
        }
        if ("pdf".equals(d.kind)) {
            return PageComposer.pdf(new File(d.path));
        }
        String html = d.html;
        if (html == null || html.trim().isEmpty()) {
            html = "<p>" + escape(readText(d.path)) + "</p>";
        }
        Spanned sp = Html.fromHtml(html);
        if (sp.length() == 0) sp = Html.fromHtml("<p> </p>");
        return PageComposer.text(sp, paper, marginMm, d.fontPt <= 0 ? 11f : d.fontPt, 1.45f);
    }

    public static Bitmap decode(String path) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, o);
        int sample = 1;
        while (o.outWidth / sample > 2600 || o.outHeight / sample > 3600) sample *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = sample;
        return BitmapFactory.decodeFile(path, o2);
    }

    public static String readText(String path) {
        try {
            File f = new File(path);
            if (!f.exists()) return "";
            byte[] b = new byte[(int) Math.min(f.length(), 2 * 1024 * 1024)];
            FileInputStream in = new FileInputStream(f);
            int r = in.read(b);
            in.close();
            String s = new String(b, 0, Math.max(r, 0), "UTF-8");
            return s.replace("\r\n", "\n");
        } catch (IOException e) {
            return "";
        }
    }

    public static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\n", "<br/>");
    }
}
