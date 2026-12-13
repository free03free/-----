package com.example.tafsir;

import android.app.*;
import android.content.*;
import android.net.*;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.Toast;
import org.json.*;

public class MainActivity extends Activity {
    static final String HOME = "https://read.tafsir.one";
    static MainActivity current;
    WebView web;
    final StringBuilder log = new StringBuilder();
    android.widget.LinearLayout bar;
    final android.os.Handler timer = new android.os.Handler();
    final Runnable sleep = () -> js("if(window._m)window._m.pause()");
    SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("app", MODE_PRIVATE);
        web = new WebView(this);
        current = this;
        android.widget.LinearLayout root = new android.widget.LinearLayout(this);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        root.addView(web, new android.widget.LinearLayout.LayoutParams(-1, 0, 1));
        bar = new android.widget.LinearLayout(this);
        button("العلامات", v -> showMarks());
        button("＋ علامة", v -> addMark());
        button("الإعدادات", v -> settings());
        root.addView(bar);
        setContentView(root);
        if (android.os.Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        Reminder.schedule(this);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setUserAgentString(s.getUserAgentString().replace("; wv", "").replace("Version/4.0 ", ""));
        CookieManager.getInstance().setAcceptCookie(true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage m) {
                if (log.length() < 3000) log.append(m.message()).append('\n');
                return true;
            }
        });
        s.setTextZoom(prefs.getInt("zoom", 100));
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (cm.getActiveNetworkInfo() == null) s.setCacheMode(WebSettings.LOAD_CACHE_ELSE_NETWORK);
        keepOn(prefs.getBoolean("keepOn", false));

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("read.tafsir.one".equals(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); }
                catch (ActivityNotFoundException e) { toast("لا يوجد تطبيق لفتح الرابط"); }
                return true;
            }
            @Override
            public void doUpdateVisitedHistory(WebView v, String url, boolean reload) { save(url); }
            @Override
            public void onPageFinished(WebView v, String url) { apply(); }
        });
        web.loadUrl(on("resume") ? prefs.getString("last", HOME) : HOME);
        apply();
    }

    void save(String url) {
        if (url != null && url.startsWith(HOME)) prefs.edit().putString("last", url).apply();
    }

    @Override
    protected void onPause() {
        save(web.getUrl());
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu m) {
        m.add(0, 0, 0, "الرئيسية"); m.add(0, 1, 1, "تحديث"); m.add(0, 2, 2, "الإعدادات");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == 0) web.loadUrl(HOME);
        else if (item.getItemId() == 1) web.reload();
        else settings();
        return true;
    }

    void button(String text, View.OnClickListener l) {
        android.widget.Button b = new android.widget.Button(this);
        b.setText(text);
        b.setOnClickListener(l);
        bar.addView(b, new android.widget.LinearLayout.LayoutParams(0, -2, 1));
    }

    boolean on(String k) {
        return prefs.getBoolean(k, k.equals("resume") || k.equals("scroll") || k.equals("audio") || k.equals("bar"));
    }

    void js(String code) { web.evaluateJavascript(code, null); }

    void apply() {
        keepOn(on("keepOn"));
        night();
        web.getSettings().setTextZoom(prefs.getInt("zoom", 100));
        bar.setVisibility(on("bar") ? View.VISIBLE : View.GONE);
        js("window._o={scroll:" + on("scroll") + ",audio:" + on("audio") + ",rate:" + prefs.getInt("rate", 100) / 100.0 + "};"
            + "if(window._m)window._m.playbackRate=window._o.rate;"
            + "if(!window._h){window._h=1;var P=HTMLMediaElement.prototype,play=P.play;"
            + "P.play=function(){var m=this;window._m=m;if(!m._h){m._h=1;"
            + "var seek=function(){var t=+localStorage.getItem('_t'+m.currentSrc);if(window._o.audio&&t>3)m.currentTime=t;m.playbackRate=window._o.rate};"
            + "m.readyState?seek():m.addEventListener('loadedmetadata',seek);"
            + "m.addEventListener('loadstart',function(){m.addEventListener('loadedmetadata',seek,{once:true})});"
            + "m.addEventListener('timeupdate',function(){if(m.currentTime>3)localStorage.setItem('_t'+m.currentSrc,m.currentTime)})}"
            + "return play.apply(m,arguments)};"
            + "document.addEventListener('scroll',function(e){var t=e.target===document?document.scrollingElement:e.target;"
            + "localStorage.setItem('_s'+location.href,t.scrollTop)},true);"
            + "var y=+localStorage.getItem('_s'+location.href);if(window._o.scroll&&y)setTimeout(function(){"
            + "var best=document.scrollingElement;document.querySelectorAll('*').forEach(function(x){"
            + "if(/auto|scroll/.test(getComputedStyle(x).overflowY)&&x.scrollHeight-x.clientHeight>best.scrollHeight-best.clientHeight)best=x});"
            + "best.scrollTop=y},1500)}");
    }

    void settings() {
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 20);
        toggle(box, "فتح آخر صفحة", "resume");
        toggle(box, "حفظ موضع التمرير", "scroll");
        toggle(box, "حفظ دقيقة الصوت", "audio");
        toggle(box, "التشغيل في الخلفية", "background");
        toggle(box, "الوضع الليلي", "night");
        toggle(box, "إبقاء الشاشة مضاءة", "keepOn");
        toggle(box, "الشريط السفلي", "bar");
        toggle(box, "تذكير الورد اليومي", "remind");
        item(box, "وقت التذكير", () -> new TimePickerDialog(this, (v, h, m) -> {
            prefs.edit().putInt("hour", h).putInt("minute", m).apply();
            Reminder.schedule(this);
        }, prefs.getInt("hour", 20), prefs.getInt("minute", 0), true).show());
        item(box, "حجم الخط", () -> choose("zoom", new int[]{80, 100, 120, 140, 170}, "%"));
        item(box, "سرعة الصوت", () -> choose("rate", new int[]{75, 100, 125, 150, 200}, "%"));
        item(box, "مؤقت الإيقاف", () -> {
            int[] mins = {0, 10, 20, 30, 60};
            new AlertDialog.Builder(this).setItems(new String[]{"إلغاء المؤقت", "10 دقائق", "20 دقيقة", "30 دقيقة", "60 دقيقة"}, (d, i) -> {
                timer.removeCallbacks(sleep);
                if (i > 0) timer.postDelayed(sleep, mins[i] * 60000L);
            }).show();
        });
        item(box, "فحص المتصفح", () -> web.evaluateJavascript(
            "(function(){var r=[navigator.userAgent];"
            + "try{localStorage.setItem('_x','1');r.push('localStorage: ok')}catch(e){r.push('localStorage: '+e)}"
            + "['indexedDB','caches','BroadcastChannel','ResizeObserver','structuredClone'].forEach(function(k){r.push(k+': '+(k in window))});"
            + "r.push('serviceWorker: '+('serviceWorker' in navigator));r.push('storage: '+!!navigator.storage);"
            + "return r.join(' | ')})()", value -> {
                android.widget.TextView t = new android.widget.TextView(this);
                t.setText(value + "\n\n" + log);
                t.setTextIsSelectable(true);
                t.setPadding(30, 20, 30, 20);
                android.widget.ScrollView sv = new android.widget.ScrollView(this);
                sv.addView(t);
                new AlertDialog.Builder(this).setTitle("فحص المتصفح").setView(sv).setPositiveButton("تم", null).show();
            }));
        item(box, "تصدير نسخة احتياطية", () -> pick(Intent.ACTION_CREATE_DOCUMENT, 10));
        item(box, "استعادة نسخة احتياطية", () -> pick(Intent.ACTION_OPEN_DOCUMENT, 11));
        item(box, "حذف كل العلامات", () -> new AlertDialog.Builder(this).setTitle("حذف كل العلامات؟")
            .setPositiveButton("حذف", (d, w) -> store(new JSONArray())).setNegativeButton("إلغاء", null).show());
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(box);
        new AlertDialog.Builder(this).setTitle("الإعدادات — أيام متتالية: " + prefs.getInt("streak", 1))
            .setView(scroll).setPositiveButton("تم", null).show();
    }

    void toggle(android.widget.LinearLayout box, String text, String key) {
        android.widget.Switch s = new android.widget.Switch(this);
        s.setText(text);
        s.setPadding(0, 24, 0, 24);
        s.setChecked(on(key));
        s.setOnCheckedChangeListener((v, c) -> {
            prefs.edit().putBoolean(key, c).apply();
            apply();
            if (key.equals("remind")) Reminder.schedule(this);
        });
        box.addView(s);
    }

    void item(android.widget.LinearLayout box, String text, Runnable r) {
        android.widget.Button b = new android.widget.Button(this);
        b.setText(text);
        b.setOnClickListener(v -> r.run());
        box.addView(b);
    }

    void choose(String key, int[] values, String unit) {
        String[] names = new String[values.length];
        for (int i = 0; i < values.length; i++) names[i] = values[i] + unit;
        new AlertDialog.Builder(this).setItems(names, (d, i) -> {
            prefs.edit().putInt(key, values[i]).apply();
            apply();
        }).show();
    }

    void pick(String action, int code) {
        Intent i = new Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        if (code == 10) i.putExtra(Intent.EXTRA_TITLE, "tafsir-backup.json");
        startActivityForResult(i, code);
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        try {
            if (code == 10) {
                try (java.io.OutputStream out = getContentResolver().openOutputStream(data.getData(), "wt")) {
                    out.write(new JSONObject(prefs.getAll()).toString().getBytes("UTF-8"));
                }
            } else {
                String text;
                try (java.util.Scanner in = new java.util.Scanner(getContentResolver().openInputStream(data.getData()), "UTF-8")) {
                    text = in.useDelimiter("\\A").next();
                }
                JSONObject o = new JSONObject(text);
                SharedPreferences.Editor e = prefs.edit();
                for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
                    String k = it.next();
                    Object v = o.get(k);
                    if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
                    else if (v instanceof Integer) e.putInt(k, (Integer) v);
                    else if (v instanceof Long) e.putLong(k, (Long) v);
                    else e.putString(k, v.toString());
                }
                e.apply();
                apply();
                Reminder.schedule(this);
            }
            toast("تم");
        } catch (Exception e) { toast("تعذرت العملية"); }
    }

    @Override
    protected void onStart() {
        super.onStart();
        stopService(new Intent(this, PlayService.class));
        long day = (System.currentTimeMillis() + java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis())) / 86400000L;
        long last = prefs.getLong("day", 0);
        if (day != last) prefs.edit().putLong("day", day)
            .putInt("streak", day == last + 1 ? prefs.getInt("streak", 0) + 1 : 1).apply();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (on("background") && !isFinishing()) {
            Intent i = new Intent(this, PlayService.class);
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        } else js("if(window._m)window._m.pause()");
    }

    @Override
    protected void onDestroy() {
        stopService(new Intent(this, PlayService.class));
        timer.removeCallbacks(sleep);
        current = null;
        web.destroy();
        super.onDestroy();
    }

    void keepOn(boolean on) {
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    void night() {
        String f = prefs.getBoolean("night", false) ? "invert(0.92) hue-rotate(180deg)" : "";
        web.evaluateJavascript("document.documentElement.style.filter='" + f + "'", null);
    }

    JSONArray marks() {
        try { return new JSONArray(prefs.getString("marks", "[]")); }
        catch (JSONException e) { return new JSONArray(); }
    }

    void store(JSONArray a) { prefs.edit().putString("marks", a.toString()).apply(); }

    void addMark() {
        final android.widget.EditText name = new android.widget.EditText(this);
        name.setText(web.getTitle());
        final String url = web.getUrl();
        new AlertDialog.Builder(this).setTitle("اسم العلامة").setView(name)
            .setPositiveButton("حفظ", (d, w) -> {
                try {
                    store(marks().put(new JSONObject().put("t", name.getText().toString()).put("u", url)));
                } catch (JSONException e) { toast("تعذر الحفظ"); }
            }).setNegativeButton("إلغاء", null).show();
    }

    void showMarks() {
        final JSONArray a = marks();
        if (a.length() == 0) { toast("لا توجد علامات"); return; }
        String[] names = new String[a.length()];
        for (int i = 0; i < a.length(); i++) names[i] = a.optJSONObject(i).optString("t");
        new AlertDialog.Builder(this).setTitle("العلامات").setItems(names, (d, i) ->
            new AlertDialog.Builder(this).setTitle(names[i])
                .setPositiveButton("فتح", (x, w) -> web.loadUrl(a.optJSONObject(i).optString("u")))
                .setNegativeButton("حذف", (x, w) -> { a.remove(i); store(a); })
                .show()
        ).show();
    }

    void toast(String t) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show(); }
}
