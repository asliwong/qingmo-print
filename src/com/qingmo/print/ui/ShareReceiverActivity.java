package com.qingmo.print.ui;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import com.qingmo.print.core.Doc;
import com.qingmo.print.core.DocStore;
import com.qingmo.print.core.Importer;
import com.qingmo.print.util.Ui;

import java.util.ArrayList;

/**
 * 接收「其他应用打开 / 分享」过来的文件。
 * 微信里：长按文件 → 其他应用打开 → 轻墨打印。
 */
public class ShareReceiverActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent it = getIntent();
        if (it == null) { finish(); return; }
        String action = it.getAction();
        String mime = it.getType();
        DocStore store = new DocStore(this);

        if (Intent.ACTION_SEND_MULTIPLE.equals(action)) {
            ArrayList<Uri> uris = it.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if (uris == null || uris.isEmpty()) { finish(); return; }
            String lastId = null;
            for (Uri u : uris) {
                Doc d = Importer.importUri(this, u, null, mime);
                if (d != null) { store.save(d); lastId = d.id; }
            }
            if (lastId != null) {
                Intent i = new Intent(this, PreviewActivity.class);
                i.putExtra("docId", lastId);
                startActivity(i);
            } else {
                Ui.toast(this, "文件读不进来");
            }
            finish();
            return;
        }

        Uri uri = it.getParcelableExtra(Intent.EXTRA_STREAM);
        if (uri == null) uri = it.getData();
        if (uri == null) {
            // 有些应用只给文字
            String text = it.getStringExtra(Intent.EXTRA_TEXT);
            if (text != null && !text.trim().isEmpty()) {
                Doc d = new Doc();
                d.id = DocStore.newId();
                d.title = "剪贴内容";
                d.kind = "text";
                d.html = "<p>" + com.qingmo.print.core.Renderer.escape(text) + "</p>";
                d.updated = System.currentTimeMillis();
                store.save(d);
                Intent i = new Intent(this, PreviewActivity.class);
                i.putExtra("docId", d.id);
                startActivity(i);
            }
            finish();
            return;
        }

        Doc d = Importer.importUri(this, uri, null, mime);
        if (d == null) {
            Ui.toast(this, "读取失败，试试先在文件管理里另存一份");
            finish();
            return;
        }
        store.save(d);
        Intent i = new Intent(this, PreviewActivity.class);
        i.putExtra("docId", d.id);
        startActivity(i);
        finish();
    }
}
