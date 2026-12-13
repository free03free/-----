package com.example.tafsir;

import android.app.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.function.Consumer;

class Sheet {
    static final int GREEN = 0xFF255B49;
    final Dialog d;
    final Activity a;
    final LinearLayout box;
    final boolean dark;
    LinearLayout card;
    private ScrollView sv;

    int scrollY() { return sv == null ? 0 : sv.getScrollY(); }

    void scrollTo(int y) { if (sv != null && y > 0) sv.post(() -> sv.scrollTo(0, y)); }

    static int bg(boolean dark) { return dark ? 0xFF121514 : 0xFFF4F6F5; }
    static int surface(boolean dark) { return dark ? 0xFF1E2321 : 0xFFFFFFFF; }
    static int text(boolean dark) { return dark ? 0xFFE8ECEA : 0xFF1B1F1D; }

    int dp(int v) { return (int) (v * a.getResources().getDisplayMetrics().density); }

    static GradientDrawable round(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(r);
        return g;
    }

    Sheet(Activity a, String title, boolean dark) {
        this.a = a;
        this.dark = dark;
        d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(16), dp(10), dp(16), dp(24));
        View handle = new View(a);
        handle.setBackground(round(0x66888888, dp(3)));
        LinearLayout.LayoutParams h = new LinearLayout.LayoutParams(dp(40), dp(4));
        h.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(handle, h);
        TextView t = label(title, 21, text(dark));
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setPadding(dp(4), dp(14), dp(4), dp(4));
        box.addView(t);
    }

    TextView label(String s, int size, int color) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(size * a.getSharedPreferences("app", 0).getInt("usz", 100) / 100f);
        t.setTextColor(color);
        return t;
    }

    void section(String name) {
        TextView t = label(name, 13, dark ? 0xFF7FC4AC : GREEN);
        t.setPadding(dp(8), dp(16), dp(8), dp(6));
        box.addView(t);
        card = null;
    }

    private LinearLayout line(String title) {
        if (card == null) {
            card = new LinearLayout(a);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(round(surface(dark), dp(16)));
            box.addView(card);
        }
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(4), dp(16), dp(4));
        r.setMinimumHeight(dp(54));
        r.addView(label(title, 16, text(dark)), new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(r);
        return r;
    }

    TextView row(String title, String value, Runnable action) {
        LinearLayout r = line(title);
        TextView v = label(value, 14, 0xFF8A948F);
        r.addView(v);
        r.setOnClickListener(x -> action.run());
        return v;
    }

    void toggle(String title, boolean checked, Consumer<Boolean> action) {
        LinearLayout r = line(title);
        Switch s = new Switch(a);
        s.setChecked(checked);
        s.setOnCheckedChangeListener((x, c) -> action.accept(c));
        r.addView(s);
        r.setOnClickListener(x -> s.toggle());
    }

    void show() {
        sv = new ScrollView(a);
        sv.addView(box);
        float r = dp(24);
        GradientDrawable g = round(bg(dark), 0);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sv.setBackground(g);
        d.setContentView(sv);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setGravity(Gravity.BOTTOM);
        d.show();
        w.setLayout(-1, -2);
    }
}
