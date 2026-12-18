package com.qingmo.print.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.qingmo.print.R;
import com.qingmo.print.core.Doc;
import com.qingmo.print.core.DocStore;
import com.qingmo.print.util.Ui;

import java.util.List;

public class DocListActivity extends Activity {

    private DocStore store;
    private LinearLayout box;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new DocStore(this);
        Ui.statusBar(this, Ui.BG, true);
        setContentView(build());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);

        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        ImageView back = Ui.icon(this, R.drawable.ic_back, 21, Ui.INK);
        FrameLayout bw = new FrameLayout(this);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(Ui.dp(this, 21), Ui.dp(this, 21));
        ilp.gravity = Gravity.CENTER;
        bw.addView(back, ilp);
        bw.setOnClickListener(v -> finish());
        bar.addView(bw, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        bar.addView(Ui.text(this, "我的文档", 17, Ui.INK, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView add = Ui.text(this, "新建", 13, Ui.PRIMARY, true);
        add.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6));
        add.setOnClickListener(v -> startActivity(new Intent(this, EditorActivity.class)));
        bar.addView(add);
        root.addView(bar);

        ScrollView sv = new ScrollView(this);
        box = Ui.col(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 6), Ui.dp(this, 18), Ui.dp(this, 30));
        sv.addView(box);
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private void refresh() {
        box.removeAllViews();
        List<Doc> list = store.list();
        if (list.isEmpty()) {
            LinearLayout empty = Ui.col(this);
            empty.setPadding(Ui.dp(this, 10), Ui.dp(this, 40), Ui.dp(this, 10), Ui.dp(this, 10));
            TextView t = Ui.text(this, "还没有文档", 15, Ui.INK2, true);
            t.setGravity(Gravity.CENTER);
            empty.addView(t);
            TextView s = Ui.text(this, "从微信里长按文件 → 其他应用打开 → 轻墨打印", 12.5f, Ui.INK3, false);
            s.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 8);
            empty.addView(s, lp);
            box.addView(empty);
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            final Doc d = list.get(i);
            LinearLayout row = Ui.row(this);
            row.setBackground(Ui.round(this, Ui.CARD, 18));
            row.setPadding(Ui.dp(this, 14), Ui.dp(this, 13), Ui.dp(this, 12), Ui.dp(this, 13));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.topMargin = Ui.dp(this, 10);
            row.setLayoutParams(lp);

            int icon = "pdf".equals(d.kind) ? R.drawable.ic_pdf
                    : "image".equals(d.kind) ? R.drawable.ic_img : R.drawable.ic_doc;
            int color = "pdf".equals(d.kind) ? 0xFFFCE9E9
                    : "image".equals(d.kind) ? 0xFFE9F6EE : 0xFFE8EFFD;
            int tint = "pdf".equals(d.kind) ? 0xFFD94841
                    : "image".equals(d.kind) ? 0xFF1E9E52 : 0xFF2C5CE6;
            row.addView(Ui.iconBadge(this, icon, 42, color, 21, tint));

            LinearLayout mid = Ui.col(this);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            mlp.leftMargin = Ui.dp(this, 12);
            row.addView(mid, mlp);
            TextView t = Ui.text(this, d.title, 14.5f, Ui.INK, true);
            t.setMaxLines(1);
            t.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            mid.addView(t);
            mid.addView(Ui.text(this, kindName(d.kind) + " · " + sizeText(d), 11.5f, Ui.INK3, false));

            row.setOnClickListener(v -> {
                Intent it = new Intent(this, PreviewActivity.class);
                it.putExtra("docId", d.id);
                startActivity(it);
            });
            row.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setTitle("删除「" + d.title + "」？")
                        .setPositiveButton("删除", (x, y) -> { store.delete(d); refresh(); })
                        .setNegativeButton("取消", null)
                        .show();
                return true;
            });
            Ui.pressable(this, row, 0x14000000);
            box.addView(row);
        }
    }

    private String kindName(String k) {
        if ("pdf".equals(k)) return "PDF";
        if ("image".equals(k)) return "图片";
        if ("word".equals(k)) return "Word";
        return "文本";
    }

    private String sizeText(Doc d) {
        if (d.path == null || d.path.isEmpty()) return "未落盘";
        java.io.File f = new java.io.File(d.path);
        if (!f.exists()) return "已删除";
        long b = f.length();
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return (b / 1024) + " KB";
        return String.format("%.1f MB", b / 1024f / 1024f);
    }
}
