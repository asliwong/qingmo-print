package com.qingmo.print.util;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** 极简 UI 工具：统一配色、圆角、间距、卡片，全部代码构建，无第三方库。 */
public final class Ui {

    public static final int BG = 0xFFF4F5F8;
    public static final int CARD = 0xFFFFFFFF;
    public static final int INK = 0xFF12141A;
    public static final int INK2 = 0xFF5F6675;
    public static final int INK3 = 0xFF9AA0AC;
    public static final int LINE = 0xFFE9EBF0;
    public static final int PRIMARY = 0xFF1F4FD8;
    public static final int PRIMARY_DEEP = 0xFF12327F;
    public static final int OK = 0xFF16A34A;
    public static final int WARN = 0xFFE8A33D;
    public static final int BAD = 0xFFDC2626;

    private Ui() {}

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable round(Context c, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable roundStroke(Context c, int color, int strokeColor, float radiusDp) {
        GradientDrawable d = round(c, color, radiusDp);
        d.setStroke(dp(c, 1), strokeColor);
        return d;
    }

    public static GradientDrawable gradient(Context c, int from, int to, float radiusDp) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{from, to});
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static View pressable(Context c, View v, int rippleColor) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), v.getBackground(), null));
        return v;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(dp(c, 3), 1f);
        return t;
    }

    public static TextView title(Context c, String s) {
        return text(c, s, 22, INK, true);
    }

    public static TextView section(Context c, String s) {
        TextView t = text(c, s, 13.5f, INK2, true);
        t.setLetterSpacing(0.04f);
        return t;
    }

    public static View gap(Context c, float dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, dp)));
        return v;
    }

    public static View hgap(Context c, float dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, dp), 1));
        return v;
    }

    public static ImageView icon(Context c, int res, int sizeDp, int tint) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(res);
        iv.setColorFilter(tint);
        int s = dp(c, sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        return iv;
    }

    /** 图标 + 浅色圆形底 */
    public static FrameLayout iconBadge(Context c, int res, int badgeDp, int bgColor, int iconSizeDp, int tint) {
        FrameLayout f = new FrameLayout(c);
        int s = dp(c, badgeDp);
        f.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        f.setBackground(round(c, bgColor, badgeDp / 2f));
        ImageView iv = icon(c, res, iconSizeDp, tint);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(c, iconSizeDp), dp(c, iconSizeDp));
        lp.gravity = Gravity.CENTER;
        f.addView(iv, lp);
        return f;
    }

    public static TextView button(Context c, String label, int bgColor, int textColor, float radiusDp, float heightDp) {
        TextView b = text(c, label, 15, textColor, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(round(c, bgColor, radiusDp));
        b.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, heightDp)));
        return b;
    }

    public static TextView chip(Context c, String label, boolean selected) {
        TextView t = text(c, label, 13, selected ? 0xFFFFFFFF : INK2, selected);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        t.setBackground(round(c, selected ? PRIMARY : 0xFFF0F2F6, 12));
        return t;
    }

    public static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }

    public static void statusBar(Activity a, int color, boolean darkIcons) {
        Window w = a.getWindow();
        w.setStatusBarColor(color);
        View dv = w.getDecorView();
        int flags = dv.getSystemUiVisibility();
        if (darkIcons) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        } else {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        dv.setSystemUiVisibility(flags);
    }

    /** 顶部返回栏：‹ 标题 ................ 右侧可选按钮 */
    public static LinearLayout topBar(Activity a, String titleText, View rightView, Runnable onBack) {
        LinearLayout bar = row(a);
        bar.setPadding(dp(a, 12), dp(a, 10), dp(a, 16), dp(a, 10));
        ImageView back = new ImageView(a);
        back.setImageResource(com.qingmo.print.R.drawable.ic_back);
        back.setColorFilter(INK);
        int s = dp(a, 40);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(s, s);
        blp.rightMargin = dp(a, 4);
        back.setLayoutParams(blp);
        back.setPadding(dp(a, 9), dp(a, 9), dp(a, 9), dp(a, 9));
        back.setBackground(round(a, 0x00000000, 20));
        back.setOnClickListener(v -> { if (onBack != null) onBack.run(); else a.finish(); });
        bar.addView(back);
        TextView t = text(a, titleText, 17, INK, true);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (rightView != null) bar.addView(rightView);
        return bar;
    }
}
