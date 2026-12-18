package com.qingmo.print.core;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** 把微信 / 文件管理器 / 系统选择器给过来的 Uri 落到本地文档库。 */
public final class Importer {

    private Importer() {}

    public static String displayName(Context c, Uri uri) {
        String name = null;
        try {
            ContentResolver cr = c.getContentResolver();
            Cursor cur = cr.query(uri, null, null, null, null);
            if (cur != null) {
                int idx = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (cur.moveToFirst() && idx >= 0) name = cur.getString(idx);
                cur.close();
            }
        } catch (Exception ignored) {}
        if (name == null || name.isEmpty()) {
            name = uri.getLastPathSegment();
            if (name != null && name.contains("/")) name = name.substring(name.lastIndexOf('/') + 1);
        }
        return name == null || name.isEmpty() ? "未命名" : name;
    }

    public static String ext(String name) {
        int i = name.lastIndexOf('.');
        return i > 0 ? name.substring(i + 1).toLowerCase() : "";
    }

    public static String kindOf(String name, String mime) {
        String e = ext(name);
        if (e.equals("docx") || e.equals("doc") || e.equals("rtf")) return "word";
        if (e.equals("pdf")) return "pdf";
        if (e.equals("jpg") || e.equals("jpeg") || e.equals("png") || e.equals("webp")
                || e.equals("bmp") || e.equals("heic")) return "image";
        if (mime != null) {
            if (mime.contains("word")) return "word";
            if (mime.contains("pdf")) return "pdf";
            if (mime.startsWith("image/")) return "image";
        }
        return "text";
    }

    /** 复制到本地并建一条 Doc 记录（不落索引，由调用方保存） */
    public static Doc importUri(Context c, Uri uri, String hintName, String mime) {
        String name = hintName != null && !hintName.isEmpty() ? hintName : displayName(c, uri);
        String kind = kindOf(name, mime);
        String e = ext(name);
        DocStore store = new DocStore(c);
        Doc d = new Doc();
        d.id = DocStore.newId();
        d.title = name;
        d.kind = kind;
        d.updated = System.currentTimeMillis();
        File out = store.fileFor(d.id, e.isEmpty() ? "bin" : e);
        try {
            InputStream in = c.getContentResolver().openInputStream(uri);
            if (in == null) return null;
            FileOutputStream fo = new FileOutputStream(out);
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) fo.write(buf, 0, n);
            fo.close();
            in.close();
            d.path = out.getAbsolutePath();
        } catch (Exception ex) {
            return null;
        }
        if ("word".equals(kind)) {
            try {
                d.html = DocxParser.toHtml(out);
            } catch (Throwable t) {
                d.html = "<p>" + escape(name) + "</p><p><i>该 Word 的排版较复杂，已按纯文本提取。</i></p>";
            }
        }
        return d;
    }

    public static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
