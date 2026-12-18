package com.qingmo.print.core;

import org.json.JSONObject;

/** 一份可打印文档。 */
public class Doc {
    public String id = "";
    public String title = "";
    /** word | pdf | image | text */
    public String kind = "text";
    /** 原始文件绝对路径（导入或新建后都存本地） */
    public String path = "";
    /** 可编辑富文本（word/text 才有），HTML 片段 */
    public String html = "";
    public long updated = 0;
    /** 0=A4 1=A5 */
    public int paper = 0;
    /** 页边距，毫米 */
    public int marginMm = 15;
    public boolean duplex = false;
    public int copies = 1;
    /** 正文字号（磅） */
    public int fontPt = 11;

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("title", title);
            o.put("kind", kind);
            o.put("path", path);
            o.put("html", html);
            o.put("updated", updated);
            o.put("paper", paper);
            o.put("marginMm", marginMm);
            o.put("duplex", duplex);
            o.put("copies", copies);
            o.put("fontPt", fontPt);
        } catch (Exception ignored) {}
        return o;
    }

    public static Doc from(JSONObject o) {
        Doc d = new Doc();
        d.id = o.optString("id");
        d.title = o.optString("title");
        d.kind = o.optString("kind", "text");
        d.path = o.optString("path");
        d.html = o.optString("html");
        d.updated = o.optLong("updated");
        d.paper = o.optInt("paper", 0);
        d.marginMm = o.optInt("marginMm", 15);
        d.duplex = o.optBoolean("duplex");
        d.copies = o.optInt("copies", 1);
        d.fontPt = o.optInt("fontPt", 11);
        return d;
    }

    public boolean editable() {
        return "text".equals(kind) || "word".equals(kind);
    }
}
