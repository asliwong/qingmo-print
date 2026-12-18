package com.qingmo.print.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Html;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.StyleSpan;
import android.text.style.AbsoluteSizeSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.qingmo.print.R;
import com.qingmo.print.core.Doc;
import com.qingmo.print.core.DocStore;
import com.qingmo.print.util.Ui;

/** 手机上的轻量富文本编辑：字号、加粗、对齐，写完直接排版打印。 */
public class EditorActivity extends Activity {

    private EditText body;
    private Doc doc;
    private DocStore store;
    private int fontPt = 11;
    private TextView fontLabel;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new DocStore(this);
        String id = getIntent().getStringExtra("docId");
        if (id != null) doc = store.get(id);
        boolean isNew = doc == null;
        if (isNew) {
            doc = new Doc();
            doc.id = DocStore.newId();
            doc.title = "未命名文档";
            doc.kind = "text";
        }
        fontPt = doc.fontPt <= 0 ? 11 : doc.fontPt;
        Ui.statusBar(this, Ui.BG, true);
        setContentView(build(isNew));
        if (doc.html != null && !doc.html.isEmpty()) {
            body.setText(Html.fromHtml(doc.html));
        }
    }

    private View build(boolean isNew) {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);

        // 顶栏
        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        TextView cancel = Ui.text(this, "取消", 14, Ui.INK2, false);
        cancel.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        cancel.setOnClickListener(v -> finish());
        bar.addView(cancel);
        TextView title = Ui.text(this, isNew ? "新建文档" : "编辑", 16, Ui.INK, true);
        title.setGravity(Gravity.CENTER);
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView done = Ui.text(this, "预览", 14, Ui.PRIMARY, true);
        done.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        done.setOnClickListener(v -> saveAndPreview());
        bar.addView(done);
        root.addView(bar);

        // 标题输入
        final EditText titleInput = new EditText(this);
        titleInput.setText(doc.title);
        titleInput.setTextSize(17);
        titleInput.setHint("标题");
        titleInput.setTextColor(Ui.INK);
        titleInput.setHintTextColor(Ui.INK3);
        titleInput.setBackground(null);
        titleInput.setSingleLine(true);
        titleInput.setPadding(Ui.dp(this, 22), Ui.dp(this, 6), Ui.dp(this, 22), Ui.dp(this, 6));
        titleInput.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable s) {
                doc.title = s.toString().trim().isEmpty() ? "未命名文档" : s.toString().trim();
            }
        });
        root.addView(titleInput);

        LinearLayout paper = Ui.col(this);
        paper.setBackground(Ui.round(this, Ui.CARD, 8));
        paper.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        plp.setMargins(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 10));
        root.addView(paper, plp);

        body = new EditText(this);
        body.setGravity(Gravity.TOP | Gravity.START);
        body.setBackground(null);
        body.setTextColor(Ui.INK);
        body.setHint("在这里写…");
        body.setHintTextColor(Ui.INK3);
        body.setTextSize(fontPt);
        body.setLineSpacing(Ui.dp(this, 4), 1f);
        body.setPadding(0, 0, 0, 0);
        paper.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 工具栏
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setBackgroundColor(0xFFFFFFFF);
        LinearLayout tools = Ui.row(this);
        tools.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));

        tools.addView(toolBtn("A-", v -> changeFont(-1)));
        tools.addView(Ui.hgap(this, 8));
        tools.addView(toolBtn("A+", v -> changeFont(1)));
        tools.addView(Ui.hgap(this, 8));
        TextView bold = toolBtn("B", v -> toggleBold());
        bold.setTypeface(Typeface.DEFAULT_BOLD);
        tools.addView(bold);
        tools.addView(Ui.hgap(this, 8));
        tools.addView(toolBtn("左", v -> body.setGravity(Gravity.TOP | Gravity.START)));
        tools.addView(Ui.hgap(this, 8));
        tools.addView(toolBtn("中", v -> body.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL)));
        tools.addView(Ui.hgap(this, 8));
        tools.addView(toolBtn("右", v -> body.setGravity(Gravity.TOP | Gravity.END)));
        tools.addView(Ui.hgap(this, 12));
        fontLabel = Ui.text(this, fontPt + "pt", 12, Ui.INK3, false);
        tools.addView(fontLabel);
        hs.addView(tools);
        root.addView(hs, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return root;
    }

    private TextView toolBtn(String label, View.OnClickListener l) {
        TextView t = Ui.text(this, label, 14, Ui.INK, false);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(Ui.dp(this, 40));
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        t.setBackground(Ui.round(this, 0xFFF1F3F7, 10));
        t.setOnClickListener(l);
        return t;
    }

    private void changeFont(int delta) {
        fontPt = Math.max(8, Math.min(28, fontPt + delta));
        if (fontLabel != null) fontLabel.setText(fontPt + "pt");
        int s = body.getSelectionStart(), e = body.getSelectionEnd();
        if (s != e && s >= 0) {
            Spannable sp = body.getText();
            AbsoluteSizeSpan[] old = sp.getSpans(s, e, AbsoluteSizeSpan.class);
            for (AbsoluteSizeSpan o : old) sp.removeSpan(o);
            sp.setSpan(new AbsoluteSizeSpan(fontPt, true), s, e, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        } else {
            body.setTextSize(fontPt);
        }
    }

    private void toggleBold() {
        int s = body.getSelectionStart(), e = body.getSelectionEnd();
        if (s == e || s < 0) {
            Ui.toast(this, "先选中要加粗的文字");
            return;
        }
        Spannable sp = body.getText();
        StyleSpan[] old = sp.getSpans(s, e, StyleSpan.class);
        boolean hasBold = false;
        for (StyleSpan o : old) if (o.getStyle() == Typeface.BOLD) hasBold = true;
        for (StyleSpan o : old) if (o.getStyle() == Typeface.BOLD) sp.removeSpan(o);
        if (!hasBold) sp.setSpan(new StyleSpan(Typeface.BOLD), s, e, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private void saveAndPreview() {
        SpannableStringBuilder sb = new SpannableStringBuilder(body.getText());
        String html;
        try {
            html = Html.toHtml(sb);
        } catch (Throwable t) {
            html = "<p>" + com.qingmo.print.core.Renderer.escape(sb.toString()) + "</p>";
        }
        if (html.trim().isEmpty()) html = "<p> </p>";
        doc.html = html;
        doc.fontPt = fontPt;
        doc.updated = System.currentTimeMillis();
        store.save(doc);
        Intent i = new Intent(this, PreviewActivity.class);
        i.putExtra("docId", doc.id);
        startActivity(i);
        finish();
    }
}
