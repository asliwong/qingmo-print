package com.qingmo.print.core;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 本地文档库：docs/ 目录 + index.json 索引。 */
public class DocStore {

    private final Context ctx;

    public DocStore(Context c) { this.ctx = c.getApplicationContext(); }

    private File dir() {
        File d = new File(ctx.getFilesDir(), "docs");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private File index() { return new File(dir(), "index.json"); }

    public File fileFor(String id, String ext) {
        return new File(dir(), id + (ext == null || ext.isEmpty() ? "" : "." + ext));
    }

    public List<Doc> list() {
        List<Doc> out = new ArrayList<>();
        File f = index();
        if (!f.exists()) return out;
        try {
            byte[] b = new byte[(int) f.length()];
            FileInputStream in = new FileInputStream(f);
            int r = in.read(b);
            in.close();
            JSONArray arr = new JSONArray(new String(b, 0, Math.max(r, 0), "UTF-8"));
            for (int i = 0; i < arr.length(); i++) {
                Doc d = Doc.from(arr.getJSONObject(i));
                if (!d.path.isEmpty() && !new File(d.path).exists()) continue;
                out.add(d);
            }
        } catch (Exception ignored) {}
        Collections.sort(out, (a, b) -> Long.compare(b.updated, a.updated));
        return out;
    }

    public Doc get(String id) {
        for (Doc d : list()) if (d.id.equals(id)) return d;
        return null;
    }

    public void save(Doc d) {
        if (d.updated == 0) d.updated = System.currentTimeMillis();
        List<Doc> all = list();
        boolean replaced = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(d.id)) { all.set(i, d); replaced = true; break; }
        }
        if (!replaced) all.add(0, d);
        JSONArray arr = new JSONArray();
        for (Doc x : all) arr.put(x.toJson());
        try {
            FileOutputStream out = new FileOutputStream(index());
            out.write(arr.toString().getBytes("UTF-8"));
            out.close();
        } catch (Exception ignored) {}
    }

    public void delete(Doc d) {
        List<Doc> all = list();
        all.removeIf(x -> x.id.equals(d.id));
        JSONArray arr = new JSONArray();
        for (Doc x : all) arr.put(x.toJson());
        try {
            FileOutputStream out = new FileOutputStream(index());
            out.write(arr.toString().getBytes("UTF-8"));
            out.close();
        } catch (Exception ignored) {}
        if (!d.path.isEmpty()) new File(d.path).delete();
    }

    public static String newId() {
        return "d" + System.currentTimeMillis();
    }
}
