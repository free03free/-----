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
        LinearLayout top = new LinearLayout(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(4), dp(10), dp(4), dp(8));
        TextView t = label(title, 21, text(dark));
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        top.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView back = label("→ رجوع", 15, 0xFFFFFFFF);
        back.setTypeface(null, android.graphics.Typeface.BOLD);
        back.setBackground(round(0xFF1E88E5, dp(24)));
        back.setPadding(dp(18), dp(9), dp(18), dp(9));
        back.setOnClickListener(x -> d.dismiss());
        top.addView(back);
        box.addView(top);
    }

    TextView label(String s, int size, int color) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(size * a.getSharedPreferences("app", 0).getInt("usz", 100) / 100f);
        t.setTextColor(color);
        return t;
    }

    static final int[] ACCENTS = {0xFF00ACC1, 0xFFF59300, 0xFF8E6CD0, 0xFF43A047, 0xFFE5604D};
    private int group = -1;

    private int accent() { return ACCENTS[Math.max(0, group) % ACCENTS.length]; }

    static int alpha(int color, int al) { return (color & 0x00FFFFFF) | (al << 24); }

    static int mix(int base, int color, float f) {
        int r = (int) (((base >> 16) & 255) * (1 - f) + ((color >> 16) & 255) * f);
        int g = (int) (((base >> 8) & 255) * (1 - f) + ((color >> 8) & 255) * f);
        int b = (int) ((base & 255) * (1 - f) + (color & 255) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    // العنوان، الرمز، الوصف
    static final String[][] INFO = {
        {"أكمل من حيث توقفت", "📖", "ارجع إلى آخر موضع قرأته"},
        {"خطة الختم", "🎯", "وِرد يومي لختم القرآن"},
        {"المتابعة والعلامات", "🔖", "حفظ الموضع ونوع العلامة"},
        {"الخط والتنسيق", "🔤", "الأحجام والتغليظ والهوامش"},
        {"عرض الآيات وأرقامها", "📜", "الشرح تحت الآية ودوائر الأرقام"},
        {"المظهر والتحكم", "🎨", "الألوان والأشرطة وقفل التمرير"},
        {"الصوت", "🔊", "السرعة والمؤقت وشريط الصوت"},
        {"التنزيل والورد اليومي", "📥", "القراءة دون إنترنت والتذكير"},
        {"البيانات والصيانة", "🧰", "النسخ الاحتياطي ومسح الذاكرة"},
        {"تحديث التطبيق", "🔄", "نزّل أحدث إصدار وثبّته"},
        {"التحقق من تحديث", "🔍", ""},
        {"حفظ عادي", "📌", "يحفظ النص الظاهر على الشاشة"},
        {"حفظ متقدم (الصفحة وموضع الشرح)", "📍", "يحفظ الكلمة التي وصل إليها الشرح"},
        {"حجم خط الآيات", "🔠", ""},
        {"حجم خط الشرح", "🔠", ""},
        {"تغليظ خط الآيات (0% = بدون)", "✒", ""},
        {"تغليظ خط الشرح (0% = بدون)", "✒", ""},
        {"سرعة الصوت", "⏩", ""},
        {"مؤقت الإيقاف", "⏲", "يوقف الصوت بعد مدة تختارها"},
        {"لون الخلفية", "🎨", ""},
        {"عرض الشرح تحت كل آية", "📑", "كل آية ثم شرحها"},
        {"التذكير", "🔔", "تنبيه يومي بالورد"},
        {"وقت التذكير", "⏰", ""},
        {"تنزيل هذه السورة", "⬇", "تقرؤها وتسمعها دون إنترنت"},
        {"إدارة التنزيلات", "💾", ""},
        {"قفل التمرير والتنقل", "🔒", "يمنع اللمس العارض"}
    };

    void section(String name) {
        group++;
        TextView t = label(name, 14, accent());
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setPadding(dp(8), dp(16), dp(8), dp(2));
        box.addView(t);
    }

    private TextView circle(String s, int size, int color) {
        TextView t = label(s, size, color);
        t.setGravity(Gravity.CENTER);
        t.setTextDirection(View.TEXT_DIRECTION_LTR);
        t.setBackground(round(alpha(color, 0x26), dp(30)));
        return t;
    }

    private LinearLayout line(String title) {
        int c = accent();
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), dp(10), dp(14), dp(10));
        r.setMinimumHeight(dp(68));
        GradientDrawable g = round(mix(surface(dark), c, dark ? .08f : .04f), dp(18));
        g.setStroke(dp(1) + 1, c);
        r.setBackground(g);
        String icon = null, about = "";
        for (String[] i : INFO)
            if (i[0].equals(title)) { icon = i[1]; about = i[2]; }
        if (icon != null) {
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(44), dp(44));
            ip.setMarginEnd(dp(12));
            r.addView(circle(icon, 18, c), ip);
        }
        LinearLayout words = new LinearLayout(a);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView t = label(title, 16, text(dark));
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        words.addView(t);
        if (!about.isEmpty()) words.addView(label(about, 13, 0xFF8A948F));
        r.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        box.addView(r, lp);
        return r;
    }

    TextView row(String title, String value, Runnable action) {
        LinearLayout r = line(title);
        boolean symbol = value.length() == 1 && "‹›✓✕↻⏸▶".contains(value);
        TextView v = label(symbol ? "" : value, 14, accent());
        ((LinearLayout) r.getChildAt(r.getChildCount() - 1)).addView(v, new LinearLayout.LayoutParams(-2, -2));
        if (!value.isEmpty()) {
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(36), dp(36));
            cp.setMarginStart(dp(10));
            r.addView(circle(symbol ? value : "‹", 18, accent()), cp);
        }
        r.setOnClickListener(x -> action.run());
        return v;
    }

    private GradientDrawable pill(int color) {
        GradientDrawable g = round(color, dp(15));
        g.setSize(dp(56), dp(28));
        return g;
    }

    private GradientDrawable knob(int ring) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xFFFFFFFF);
        g.setStroke(dp(3), ring);
        g.setSize(dp(28), dp(28));
        return g;
    }

    void toggle(String title, boolean checked, Consumer<Boolean> action) {
        LinearLayout r = line(title);
        Switch s = new Switch(a);
        int on = 0xFF2E7D32, off = 0xFFD32F2F;
        StateListDrawable track = new StateListDrawable(), thumb = new StateListDrawable();
        track.addState(new int[]{android.R.attr.state_checked}, pill(on));
        track.addState(new int[]{}, pill(off));
        thumb.addState(new int[]{android.R.attr.state_checked}, knob(on));
        thumb.addState(new int[]{}, knob(off));
        s.setTrackDrawable(track);
        s.setThumbDrawable(thumb);
        s.setShowText(false);
        s.setSwitchMinWidth(dp(56));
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
