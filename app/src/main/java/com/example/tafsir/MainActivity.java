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
    String lockUrl;
    android.widget.TextView follow, verseBtn;
    String folder = "";
    static final String[] FOLDERS = {"عام", "للمراجعة", "للتدبر", "للحفظ"};
    static final int[] COLORS = {0xFF3E8E74, 0xFFD98E04, 0xFF3B73C4, 0xFF9B59B6};
    final Runnable showBar = () -> this.bar.setVisibility(on("bar") ? View.VISIBLE : View.GONE);
    JSONObject pending;
    android.widget.ProgressBar progress;
    android.widget.ImageView fab;
    final StringBuilder log = new StringBuilder();
    android.widget.LinearLayout bar;
    final android.os.Handler timer = new android.os.Handler();
    final Runnable sleep = () -> js("if(window._m)window._m.pause()");
    SharedPreferences prefs;
    android.widget.TextView repBtn, wirdBar;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("app", MODE_PRIVATE);
        web = new WebView(this);
        current = this;
        android.widget.LinearLayout root = new android.widget.LinearLayout(this);
        root.setOrientation(android.widget.LinearLayout.VERTICAL);
        root.addView(web, new android.widget.LinearLayout.LayoutParams(-1, 0, 1));
        progress = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        root.addView(progress, 0, new android.widget.LinearLayout.LayoutParams(-1, 8));
        bar = new android.widget.LinearLayout(this);
        bar.setElevation(16);
        button("الرئيسية", R.drawable.ic_home, v -> { if (!locked()) web.loadUrl(HOME); });
        button("العلامات", R.drawable.ic_marks, v -> { if (!locked()) showMarks(); });
        button("إضافة علامة", R.drawable.ic_add, v -> { if (on("advanced")) quickMark(); else addMark(); });
        button("موضع الشرح", R.drawable.ic_follow, v -> web.evaluateJavascript(
            "(function(){var c=window._cur;if(!(c&&c.isConnected)){c=null;var q=document.querySelectorAll('.active,.current,.playing,.highlight,.highlighted,.hl,mark,[aria-current],[data-active=true],[data-playing]');"
            + "for(var i=0;i<q.length;i++){var e=q[i],t=e.textContent;if(t&&t.trim()&&t.length<300&&e.getClientRects().length&&!e.closest('nav,header,button,a,audio')&&!(window._p&&window._p.contains(e))){c=e;break}}if(c)window._cur=c}"
            + "if(c&&c.isConnected){c.scrollIntoView({block:'center'});return true}return false})()",
            r -> { if (!"true".equals(r)) toast("شغّل الصوت أولاً ليُعرف موضع الشرح"); }));
        follow = (android.widget.TextView) bar.getChildAt(bar.getChildCount() - 1);
        button("الآية", R.drawable.ic_verse, v -> web.evaluateJavascript("(window._showCurrent&&window._showCurrent())||false",
            r -> { if (!"true".equals(r)) toast("لم أجد الآية في هذه الصفحة"); }));
        verseBtn = (android.widget.TextView) bar.getChildAt(bar.getChildCount() - 1);
        button("تكرار", R.drawable.ic_repeat, v -> repTap());
        repBtn = (android.widget.TextView) bar.getChildAt(bar.getChildCount() - 1);
        button("الإعدادات", R.drawable.ic_set, v -> settings());
        wirdBar = new android.widget.TextView(this);
        wirdBar.setGravity(Gravity.CENTER);
        wirdBar.setTextColor(0xFFFFFFFF);
        wirdBar.setTypeface(null, android.graphics.Typeface.BOLD);
        wirdBar.setPadding(16, 14, 16, 14);
        wirdBar.setVisibility(View.GONE);
        wirdBar.setOnClickListener(v -> plan());
        root.addView(wirdBar);
        root.addView(bar);
        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        frame.addView(root);
        fab = new android.widget.ImageView(this);
        fab.setImageResource(R.drawable.ic_set);
        fab.setColorFilter(0xFFFFFFFF);
        fab.setBackground(Sheet.round(Sheet.GREEN, 200));
        fab.setPadding(28, 28, 28, 28);
        fab.setOnClickListener(v -> settings());
        android.widget.FrameLayout.LayoutParams fp = new android.widget.FrameLayout.LayoutParams(130, 130, Gravity.BOTTOM | Gravity.LEFT);
        fp.setMargins(32, 0, 0, 160);
        frame.addView(fab, fp);
        setContentView(frame);
        if (android.os.Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        Reminder.schedule(this);
        UpdateCheck.schedule(this);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        final float[] y = new float[1];
        web.setOnTouchListener((v, e) -> {
            if (on("lock")) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) y[0] = e.getY();
                boolean moved = Math.abs(e.getY() - y[0]) > 30;
                if (e.getAction() == MotionEvent.ACTION_MOVE) return true;
                if (moved && e.getAction() == MotionEvent.ACTION_UP) {
                    e.setAction(MotionEvent.ACTION_CANCEL);
                    toast("التمرير مقفل من الإعدادات");
                }
                return false;
            }
            if (!on("hide") || !on("bar")) return false;
            if (e.getAction() == MotionEvent.ACTION_DOWN) { y[0] = e.getY(); timer.removeCallbacks(showBar); }
            else if (e.getAction() == MotionEvent.ACTION_MOVE && y[0] - e.getY() > 80) bar.setVisibility(View.GONE);
            else if (e.getAction() == MotionEvent.ACTION_UP) timer.postDelayed(showBar, 1500);
            return false;
        });
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        CookieManager.getInstance().setAcceptCookie(true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                progress.setProgress(p);
                progress.setVisibility(p < 100 ? View.VISIBLE : View.GONE);
            }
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
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if ("/__tfont".equals(r.getUrl().getPath())) {
                    java.io.File f = new java.io.File(getFilesDir(), "tfont");
                    if (f.exists()) {
                        try {
                            return new WebResourceResponse("font/ttf", null, 200, "OK",
                                java.util.Collections.singletonMap("Access-Control-Allow-Origin", "*"),
                                new java.io.FileInputStream(f));
                        } catch (Exception e) { }
                    }
                }
                WebResourceResponse saved = Mirror.serve(MainActivity.this, r);
                return saved != null ? saved : super.shouldInterceptRequest(v, r);
            }
            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                String m = e.getDescription() + " : " + r.getUrl();
                log.append(m).append('\n');
                if (r.isForMainFrame()) toast(m);
            }
            @Override
            public void onReceivedSslError(WebView v, SslErrorHandler h, android.net.http.SslError e) {
                h.cancel();
                log.append("SSL " + e.getPrimaryError() + " : " + e.getUrl()).append('\n');
                toast("خطأ في شهادة الأمان، تأكد من تاريخ الهاتف والشبكة");
            }
            @Override
            public void doUpdateVisitedHistory(WebView v, String url, boolean reload) { 
                if (on("lock") && lockUrl != null && !url.equals(lockUrl) && v.canGoBack()) {
                    v.post(() -> v.goBack());
                    toast("التنقل مقفل من الإعدادات");
                    return;
                }
                save(url); remember(url, v.getTitle()); }
            @Override
            public void onPageFinished(WebView v, String url) {
                js("performance.setResourceTimingBufferSize(3000)");
                apply();
                if (pending != null) { jump(pending); pending = null; }
            }
        });
        String start = on("resume") ? prefs.getString("last", HOME) : HOME;
        if (on("autosave") && prefs.contains("auto")) {
            try {
                JSONObject a = new JSONObject(prefs.getString("auto", ""));
                if (a.optString("u").startsWith(HOME)) { pending = a; start = a.optString("u"); }
            } catch (JSONException e) { }
        }
        web.loadUrl(start);
        apply();
        if (UpdateCheck.A_CHECK.equals(getIntent().getAction())) {
            setIntent(new Intent(this, MainActivity.class));
            web.postDelayed(this::checkUpdate, 1200);
        }
    }

    static final String SNAP = "(function(){if(location.protocol!=='https:')return null;var c=window._cur,m=window._m,o={u:location.href};"
        + "if(m&&m.currentSrc){o.a=Math.floor(m.currentTime);o.src=m.currentSrc}"
        + "if(c&&c.isConnected){var b=c;while(b.parentElement&&b.textContent.trim().length<40)b=b.parentElement;"
        + "o.s=b.textContent.trim().slice(0,160);o.w=c.textContent.trim();o.id=c.getAttribute('data-source-word-id')||'';o.i=Array.prototype.indexOf.call(b.querySelectorAll('*'),c)}return o})()";
    long autoMs = 15000;
    final Runnable autoTick = new Runnable() {
        @Override public void run() { autoSave(); trackPage(); timer.postDelayed(this, autoMs); }
    };

    static final String[] VMODES = {"إيقاف", "تثبيت آيات المقطع أعلى الشاشة عند النزول", "زر «الآية» في الشريط السفلي", "الضغط على رقم الآية في الشرح", "الآية الحالية تلقائياً أعلى الشاشة"};

    int vmode() {
        return prefs.contains("vmode") ? prefs.getInt("vmode", 0) : (prefs.getBoolean("pin", false) ? 1 : 0);
    }

    int autoSec() { return Math.max(3, Math.min(3600, prefs.getInt("autosec", 15))); }

    void autoSecDialog(android.widget.TextView shown) {
        android.widget.EditText e = new android.widget.EditText(this);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        e.setText(String.valueOf(autoSec()));
        e.setSelectAllOnFocus(true);
        e.setHint("عدد الثواني (3 - 3600)");
        new AlertDialog.Builder(this).setTitle("الحفظ التلقائي كل كم ثانية؟").setView(e)
            .setPositiveButton("حفظ", (d, w) -> {
                int n;
                try { n = Integer.parseInt(e.getText().toString().trim()); } catch (NumberFormatException x) { toast("أدخل رقماً صحيحاً"); return; }
                n = Math.max(3, Math.min(3600, n));
                prefs.edit().putInt("autosec", n).apply();
                shown.setText(n + " ث");
                autoMs = n * 1000L;
                timer.removeCallbacks(autoTick);
                timer.postDelayed(autoTick, autoMs);
            }).setNegativeButton("إلغاء", null).show();
    }

    void autoSave() {
        if (!on("autosave") || web == null) return;
        web.evaluateJavascript(SNAP, v -> {
            if (v == null || "null".equals(v)) return;
            try {
                JSONObject n = new JSONObject(v);
                JSONObject old = new JSONObject(prefs.getString("auto", "{}"));
                if (n.has("s") || !n.optString("u").equals(old.optString("u")))
                    prefs.edit().putString("auto", n.toString()).apply();
                else if (n.has("a")) // نفس الصفحة بلا موضع جديد: حدّث دقيقة الصوت فقط
                    prefs.edit().putString("auto", old.put("a", n.optInt("a")).put("src", n.optString("src")).toString()).apply();
            } catch (JSONException e) { }
        });
    }

    void save(String url) {
        if (url != null && url.startsWith(HOME)) prefs.edit().putString("last", url).apply();
    }

    @Override
    protected void onPause() {
        save(web.getUrl());
        autoSave();
        trackPage();
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (locked()) return;
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    void button(String text, int icon, View.OnClickListener l) {
        android.widget.TextView b = new android.widget.TextView(this);
        b.setText(text);
        b.setTextSize(barText());
        b.setGravity(Gravity.CENTER);
        b.setTextColor(0xFF3E8E74);
        android.graphics.drawable.Drawable d = getDrawable(icon).mutate();
        d.setTint(0xFF3E8E74);
        b.setCompoundDrawablesWithIntrinsicBounds(null, d, null, null);
        b.setPadding(0, 18, 0, 14);
        android.util.TypedValue t = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, t, true);
        b.setBackgroundResource(t.resourceId);
        b.setOnClickListener(l);
        bar.addView(b, new android.widget.LinearLayout.LayoutParams(0, -2, 1));
    }

    float barText() { return 12 * Math.min(130, prefs.getInt("usz", 100)) / 100f; }

    boolean on(String k) {
        return prefs.getBoolean(k, k.equals("resume") || k.equals("fit") || k.equals("autosave") || k.equals("scroll") || k.equals("audio") || k.equals("bar") || k.equals("follow") || k.equals("autoupd") || k.equals("wirdauto"));
    }

    void js(String code) { web.evaluateJavascript(code, null); }

    // معلومات عن الصفحة والتنزيل لمعرفة سبب الأعطال
    void report() {
        web.evaluateJavascript("(function(){var m=window._m||document.querySelector('audio');"
            + "return{url:location.href,audio:m?m.currentSrc:null,sw:!!(navigator.serviceWorker&&navigator.serviceWorker.controller),"
            + "words:document.querySelectorAll('[data-source-word-id]').length,ayahButtons:document.querySelectorAll('button.play-ayah[data-sa]').length,"
            + "res:performance.getEntriesByType('resource').slice(-120).map(function(e){return e.initiatorType+' '+e.name})}})()", page -> {
            StringBuilder b = new StringBuilder(page).append("\n\nDOWNLOADS\n");
            java.io.File[] dirs = Offline.root(this).listFiles();
            if (dirs != null) for (java.io.File dir : dirs)
                b.append(dir.getName()).append(" : ").append(DownService.status(this, dir))
                    .append(" : web files ").append(new java.io.File(dir, "web").list() == null ? 0 : new java.io.File(dir, "web").list().length).append('\n');
            b.append("\nLOG\n").append(log);
            ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                .setPrimaryClip(android.content.ClipData.newPlainText("report", b.toString()));
            toast("نُسخ التقرير، الصقه في المحادثة");
        });
    }

    boolean locked() {
        if (on("lock")) toast("التنقل مقفل من الإعدادات");
        return on("lock");
    }

    void apply() {
        if (!on("lock")) lockUrl = null;
        else if (lockUrl == null) lockUrl = web.getUrl();
        follow.setVisibility(on("follow") ? View.VISIBLE : View.GONE);
        verseBtn.setVisibility(vmode() == 2 ? View.VISIBLE : View.GONE);
        repBtn.setVisibility(on("repbtn") ? View.VISIBLE : View.GONE);
        updateWird();
        keepOn(on("keepOn"));
        night();
        web.getSettings().setTextZoom(prefs.getInt("zoom", 100));
        bar.setVisibility(on("bar") ? View.VISIBLE : View.GONE);
        fab.setVisibility(on("bar") ? View.GONE : View.VISIBLE);
        int th = Theme.get(prefs);
        bar.setBackgroundColor(th == 0 ? Sheet.surface(false) : android.graphics.Color.parseColor(Theme.BG[th]));
        for (int i = 0; i < bar.getChildCount(); i++)
            ((android.widget.TextView) bar.getChildAt(i)).setTextSize(barText());
        js("if(location.protocol==='https:'){window._o={vsz:" + prefs.getInt("vsz", 100) + ",zoom:" + prefs.getInt("zoom", 100) + ",mg:" + prefs.getInt("mg", 14) + ",scroll:" + on("scroll") + ",audio:" + on("audio") + ",noplayer:" + on("noplayer") + ",digits:" + on("digits") + ",ayah:" + on("ayah") + ",under:" + on("under") + ",asz:" + prefs.getInt("asz2", 100) + ",ash:" + prefs.getInt("ash", 0) + ",rsz:" + prefs.getInt("rsz", 100) + ",r3:" + prefs.getInt("r3", 120) + ",tsz:" + prefs.getInt("tsz", 100) + ",tlh:" + prefs.getInt("tlh", 100) + ",tj:" + on("tjust") + ",tfont:'" + prefs.getString("tfont", "") + "'" + ",tcv:" + prefs.getLong("tcv", 0) + ",vb:" + prefs.getInt("vbw", 0) + ",tb:" + prefs.getInt("tbw", 0) + ",fit:" + on("fit") + ",vmode:" + vmode() + ",pinh:" + prefs.getInt("pinh", 30) + ",rate:" + prefs.getInt("rate", 100) / 100.0 + "};"
            + "if(window._m)window._m.playbackRate=window._o.rate;"
            + "if(!window._h){window._h=1;"
            + "window._cw=function(){var W='[data-source-word-id]',lit=function(e){if(!e||e.closest('[data-ub]'))return false;var c=getComputedStyle(e).backgroundColor;return c!=='transparent'&&c!=='rgba(0, 0, 0, 0)'},ids=[],scan=function(rules){for(var i=0;i<rules.length;i++){var r=rules[i];if(r.selectorText){if(r.style&&r.style.backgroundColor!==''||r.style&&r.style.background){var re=/data-source-word-id=[\"']?([^\"'\\]]+)/g,m;while((m=re.exec(r.selectorText)))ids.push(m[1])}}else if(r.cssRules)scan(r.cssRules)}},ss=Array.prototype.slice.call(document.styleSheets).concat(Array.prototype.slice.call(document.adoptedStyleSheets||[])),el=null,i;for(i=0;i<ss.length;i++){try{scan(ss[i].cssRules)}catch(e){}}for(i=ids.length-1;i>=0&&!el;i--){var x=document.querySelector('[data-source-word-id=\"'+ids[i]+'\"]');if(lit(x))el=x}if(!el&&window._m){var L=Array.prototype.filter.call(document.querySelectorAll(W),lit);if(L.length&&L.length<20)el=L[0]}if(el){window._cur=el;window._ct=window._m?window._m.currentTime:0;return true}return false};window._vb=function(){return Array.prototype.slice.call(document.querySelectorAll('.result-hding:not([data-ub])'))};window._num=function(t){return parseInt(t.replace(/[^\\d٠-٩]/g,'').replace(/[٠-٩]/g,function(d){return d.charCodeAt(0)-1632}),10)};window._mn=function(el){var a=(el.getAttribute('data-sa')||'').split(',');return a.length>1?parseInt(a[1],10):window._num(el.textContent)};window._bg=function(){var tr=/rgba\\(0, 0, 0, 0\\)|transparent/,e=document.querySelector('main')||document.body,bg=getComputedStyle(e).backgroundColor;if(tr.test(bg))bg=getComputedStyle(document.body).backgroundColor;if(tr.test(bg))bg=getComputedStyle(document.documentElement).backgroundColor;if(tr.test(bg))bg='#fff';return bg};window._blockFor=function(el){var L=window._vb(),b=null;L.forEach(function(x){if(x.compareDocumentPosition(el)&4)b=x});return b||L[0]||null};window._verse=function(b,n){var c=b.cloneNode(true),tg=c.querySelector('.ayah-tag');if(tg)tg.remove();var t=c.textContent.replace(/\\s+/g,' ').trim().replace(/^﴿\\s*/,'').replace(/\\s*﴾$/,''),re=/۝\\s*([\\d٠-٩]+)/g,m,last=0,p={},f=0;while((m=re.exec(t))){p[window._num(m[1])]=t.slice(last,re.lastIndex).trim();last=re.lastIndex;f=1}return(f&&n&&p[n])?p[n]:t};window._style=function(d,b){var o=window._o,cs=getComputedStyle(b);d.style.cssText='position:fixed;top:0;left:0;right:0;z-index:2147483000;max-height:'+o.pinh+'vh;overflow:hidden;box-sizing:border-box;padding:12px 16px;direction:rtl;text-align:right;line-height:1.9;box-shadow:0 3px 12px rgba(0,0,0,.35)';d.style.background=window._bg();d.style.color=cs.color;d.style.fontFamily=cs.fontFamily;d.style.fontSize=cs.fontSize;d.style.fontWeight=cs.fontWeight};window._show=function(n,b){if(!b)return false;var d=document.getElementById('_vp');if(d)d.remove();d=document.createElement('div');d.id='_vp';window._style(d,b);d.style.overflowY='auto';d.textContent=window._verse(b,n);var x=document.createElement('div');x.textContent='اضغط للإغلاق ✕';x.style.cssText='font:12px sans-serif;opacity:.6;margin-top:8px;text-align:center';d.appendChild(x);d.onclick=function(){d.remove()};document.body.appendChild(d);return true};window._pick=function(){var H=innerHeight,pk=null;document.querySelectorAll('button.play-ayah').forEach(function(x){if(x.getBoundingClientRect().top<=H*.45)pk=x});return pk};window._showCurrent=function(){var pk=window._pick(),b=pk?window._blockFor(pk):(window._vb()[0]||null);return window._show(pk?window._mn(pk):0,b)};document.addEventListener('click',function(ev){var o=window._o;if(!o||o.vmode!==3)return;var x=ev.target,k=x&&x.closest?x.closest('.play-ayah'):null;if(!k)return;var b=window._blockFor(k);if(b)window._show(window._mn(k),b)},true);window._auto=function(){var o=window._o,d=document.getElementById('_va'),m=o.vmode;if(m!==1&&m!==4){if(d)d.remove();return}var H=innerHeight,B=window._vb(),b=null,n=0;B.forEach(function(x){if(x.getBoundingClientRect().top<=H*.45)b=x});if(m===4){var pk=window._pick();if(pk){b=window._blockFor(pk);n=window._mn(pk)}else b=null}if(!b||b.getBoundingClientRect().bottom>40){if(d)d.remove();return}var key=B.indexOf(b)+'|'+n+'|'+m+'|'+o.pinh+'|'+innerHeight;if(d&&d._k===key)return;if(!d){d=document.createElement('div');d.id='_va';d.style.pointerEvents='none';document.body.appendChild(d)}d._k=key;window._style(d,b);d.style.pointerEvents='none';d.style.zIndex='2147482000';d.textContent=window._verse(b,m===4?n:0);window._snap(d)};"
            + "window._dgs=function(){var o=window._o;if(!o||!o.ayah)return;var c='._aen{-webkit-text-fill-color:transparent}._aen::after{content:attr(data-n);display:inline-block;width:0;overflow:visible;white-space:nowrap;direction:ltr;font-size:var(--s,.55em);line-height:0;transform:translate(var(--tx,0px),var(--ty,0px));-webkit-text-fill-color:currentColor}._aen:not([data-f])::after{visibility:hidden}._ar{font-size:'+(o.rsz||100)+'%;line-height:0}._ar[data-l=x3]{font-size:'+Math.round((o.rsz||100)*(o.r3||120)/100)+'%}',s=document.getElementById('_aes');if(!s){s=document.createElement('style');s.id='_aes';document.head.appendChild(s)}if(s._c!==c){s._c=c;s.textContent=c}};window._dgf=function(){var o=window._o;if(!o||!o.ayah)return;var all=document.querySelectorAll('._aen');if(!all.length)return;var fk=(o.asz||100)+'|'+(o.rsz||100)+'|'+(o.r3||120)+'|'+(o.ash||0)+'|'+o.vsz+'|'+innerWidth+'|'+(window._ff||0),redo=window._fk!==fk;window._fk=fk;if(!window._fh&&document.fonts){window._fh=1;var bump=function(){window._ff=(window._ff||0)+1};if(document.fonts.addEventListener)document.fonts.addEventListener('loadingdone',bump);if(document.fonts.ready)document.fonts.ready.then(bump)}all.forEach(function(e){if(!redo&&e.getAttribute('data-f'))return;var cs=getComputedStyle(e),fs=parseFloat(cs.fontSize)||20,fam=cs.fontFamily,w=e.offsetWidth,pre=cs.fontStyle+' '+cs.fontWeight+' ',n=e.getAttribute('data-n')||'',ar=e.textContent,k=(o.asz||100)/100,lw=.55,la=.72,ld=0,yc=-fs*.28,s=fs*.55;try{var cv=window._cvs||(window._cvs=document.createElement('canvas').getContext('2d'));cv.font=pre+'100px '+fam;cv.direction='ltr';var L=cv.measureText(n);if(L.width>0){lw=L.width/100;la=L.actualBoundingBoxAscent/100;ld=L.actualBoundingBoxDescent/100}s=w>0?w*.95/lw:fs*.55;cv.font=pre+fs+'px '+fam;cv.direction='rtl';var R=cv.measureText('۝'+ar),h=R.actualBoundingBoxAscent+R.actualBoundingBoxDescent;if(isFinite(h)&&h>fs*.4&&h<fs*2.2){yc=(R.actualBoundingBoxDescent-R.actualBoundingBoxAscent)/2;if(la>0)s=Math.min(s,h*.5/la)}}catch(x){}s=Math.max(fs*.25,Math.min(s,fs*.9))*k;var ty=yc-(ld-la)*s/2+(o.ash||0)/100*fs,tx=(w-lw*s)/2;e.style.setProperty('--s',s.toFixed(2)+'px');e.style.setProperty('--tx',tx.toFixed(2)+'px');e.style.setProperty('--ty',ty.toFixed(2)+'px');var pr=e.parentNode;if(pr&&pr.className==='_ar'){var rr=(o.rsz||100)/100*(pr.getAttribute('data-l')==='x3'?(o.r3||120)/100:1);pr.style.verticalAlign=rr===1?'':(-(yc*(1-rr)/rr)).toFixed(2)+'px'}e.setAttribute('data-f','1')})};window._dgc=function(t){var o=window._o,p=t.parentNode;if(!p||/^(STYLE|SCRIPT|TEXTAREA)$/.test(p.nodeName)||p.className==='_aen')return;var v=t.nodeValue;if(t._dv!==undefined&&v===t._dv)return;if(t._ex){t._ex.forEach(function(n){if(n.parentNode)n.parentNode.removeChild(n)});t._ex=null}t._dv=undefined;if(!v||!/[٠-٩۰-۹]/.test(v))return;var cv=function(x){return x.replace(/[٠-٩۰-۹]/g,function(d){var c=d.charCodeAt(0);return c>=1776?c-1776:c-1632})};var out=[],el=0,add=function(it){if(typeof it==='string'){if(it==='')return;if(typeof out[out.length-1]==='string'){out[out.length-1]+=it;return}}out.push(it)};v.split(/(۝\\s*[٠-٩۰-۹]+)/).forEach(function(x,i){if(i%2&&o.ayah){var m=/^(۝\\s*)([٠-٩۰-۹]+)$/.exec(x),e=document.createElement('span');e.className='_aen';e.setAttribute('data-n',cv(m[2]));e.setAttribute('data-l',m[2].length>2?'x3':'x2');e.textContent=m[2];var w=document.createElement('span');w.className='_ar';w.setAttribute('data-l',m[2].length>2?'x3':'x2');w.appendChild(document.createTextNode(m[1]));w.appendChild(e);add(w);el=1}else add(i%2?x:(o.digits?cv(x):x))});if(!el){var r=out.join('');if(r!==v){t.nodeValue=r}return}var ref=t.nextSibling,ex=[],k=0;if(typeof out[0]==='string'){t.nodeValue=out[0];k=1}else t.nodeValue='';t._dv=t.nodeValue;for(;k<out.length;k++){var n=typeof out[k]==='string'?document.createTextNode(out[k]):out[k];p.insertBefore(n,ref);ex.push(n)}t._ex=ex};window._v1=function(b,n){var c=b.cloneNode(true),tg=c.querySelector('.ayah-tag');if(tg)tg.remove();var t=c.textContent.replace(/\\s+/g,' ').trim().replace(/^﴿\\s*/,'').replace(/\\s*﴾$/,''),re=/۝\\s*([\\d٠-٩]+)/g,m,last=0,p={},f=0;while((m=re.exec(t))){p[window._num(m[1])]=t.slice(last,re.lastIndex).trim();last=re.lastIndex;f=1}return f?(p[n]||''):t};window._cl=function(b,n){var c=b.cloneNode(true);c.setAttribute('data-ub','1');c.removeAttribute('id');c.querySelectorAll('[id]').forEach(function(x){x.removeAttribute('id')});c.querySelectorAll('[data-source-word-id]').forEach(function(x){x.removeAttribute('data-source-word-id')});c.querySelectorAll('.ayah-tag,button.play-ayah').forEach(function(x){x.remove()});var w=document.createTreeWalker(c,NodeFilter.SHOW_TEXT,null),N=[],x,txt='';while((x=w.nextNode())){N.push([x,txt.length]);txt+=x.nodeValue}if(!N.length)return null;var re=/۝\\s*([\\d٠-٩۰-۹]+)/g,m,st=0,en=-1,f=0,pe=0;while((m=re.exec(txt))){f=1;if(window._num(m[1])===n){st=pe;en=re.lastIndex;break}pe=re.lastIndex}if(!f)return c;if(en<0)return null;var pos=function(o){for(var i=N.length-1;i>=0;i--)if(o>=N[i][1])return[N[i][0],o-N[i][1]];return[N[0][0],0]},p1=pos(st),p2=pos(en),r=document.createRange();r.setStart(p2[0],p2[1]);r.setEnd(c,c.childNodes.length);r.deleteContents();r=document.createRange();r.setStart(c,0);r.setEnd(p1[0],p1[1]);r.deleteContents();c.querySelectorAll('._aen,._ar').forEach(function(e){if(!e.textContent)e.remove()});return c.textContent.trim()?c:null};window._ubs=[];window._ds=function(){var o=window._o;if(!o||!o.under)return;window._ubs=window._ubs.filter(function(x){if(x._a.isConnected)return true;x.remove();return false});var hp=function(a){var p=a.previousSibling;while(p){if(p.nodeType===1||(p.nodeType===3&&p.nodeValue.trim()))return true;p=p.previousSibling}return false};document.querySelectorAll('button.play-ayah').forEach(function(k){if(k._ub&&k._ub.isConnected)return;var b=window._blockFor(k);if(!b||b.contains(k))return;var n=window._mn(k);if(!n)return;var a=k;while(a.parentElement&&a.parentElement!==document.body&&!hp(a)&&/^(inline|contents)/.test(getComputedStyle(a.parentElement).display))a=a.parentElement;if(!a.parentNode||a.contains(b))return;var key=b.textContent.length+'|'+n;for(var i=0;i<window._ubs.length;i++)if(window._ubs[i]._a===a&&window._ubs[i]._k===key)return;var d=window._cl(b,n);if(!d)return;d.style.setProperty('display','block','important');d._a=a;d._k=key;a.parentNode.insertBefore(d,a);k._ub=d;window._ubs.push(d)})};window._snap=function(d){var o=window._o,cs=getComputedStyle(d),lh=parseFloat(cs.lineHeight),pv=(parseFloat(cs.paddingTop)||0)+(parseFloat(cs.paddingBottom)||0);if(!(lh>0))return;var H=innerHeight*o.pinh/100,n=Math.max(1,Math.floor((H-pv)/lh));d.style.maxHeight=Math.min(H,n*lh+pv)+'px'};window._FF={sans:'sans-serif',serif:'serif',custom:'_TF,serif'};window._tl=[];window._dtd=1;window._dt=function(){var o=window._o;if(!o||o.tsz===undefined)return;if(!window._tmo){window._tmo=new MutationObserver(function(){window._dtd=1});window._tmo.observe(document.body,{childList:true,subtree:true})}var key=[o.tsz,o.tlh,o.tj,o.tfont,o.tcv].join('|'),chg=window._tk!==key;if(!chg&&!window._dtd)return;window._dtd=0;window._tk=key;var def=o.tsz==100&&o.tlh==100&&!o.tj&&!o.tfont,P=['font-size','font-family','line-height','text-align'],fe=document.getElementById('_tfs');if(o.tfont==='custom'){if(!fe){fe=document.createElement('style');fe.id='_tfs';document.head.appendChild(fe)}var cc='@font-face{font-family:_TF;src:url(/__tfont?v='+o.tcv+')}';if(fe.textContent!==cc)fe.textContent=cc}else if(fe)fe.remove();if(chg||def){window._tl.forEach(function(e){P.forEach(function(q,i){var v=e._s0&&e._s0[i];if(v&&v[0])e.style.setProperty(q,v[0],v[1]);else e.style.removeProperty(q)});delete e._f0});window._tl=[]}if(def)return;var B=Array.prototype.slice.call(document.querySelectorAll('button.play-ayah')),V=Array.prototype.slice.call(document.querySelectorAll('.result-hding:not([data-ub])')),A=B.concat(V);if(!A.length)return;var R=A[0].parentElement;while(R&&!A.every(function(n){return R.contains(n)}))R=R.parentElement;if(!R)return;if(R===document.body||R===document.documentElement)R=document.querySelector('main')||R;var ex=function(p){return p.closest('.result-hding,[data-ub],button,script,style,textarea,#_vp,#_va,._aen,#player-cont')||(window._p&&window._p.contains(p))},w=document.createTreeWalker(R,NodeFilter.SHOW_TEXT,null),n,T=[];while((n=w.nextNode()))if(n.nodeValue.trim())T.push(n);var S=[];T.forEach(function(t){var p=t.parentElement;if(!p||ex(p))return;var g=p;if(p.querySelector('.result-hding')){g=document.createElement('span');g.className='_tw';p.insertBefore(g,t);g.appendChild(t)}if(S.indexOf(g)<0)S.push(g)});var top=S.filter(function(e){for(var a=e.parentElement;a;a=a.parentElement)if(a._f0)return false;return !e._f0}),I=top.map(function(e){var cs=getComputedStyle(e),f=parseFloat(cs.fontSize)||16,l=parseFloat(cs.lineHeight);return{e:e,f:f,r:l>0?l/f:1.7,d:cs.display}});I.forEach(function(x){var e=x.e;e._s0=P.map(function(q){return[e.style.getPropertyValue(q),e.style.getPropertyPriority(q)]});e._f0=1;window._tl.push(e);e.style.setProperty('font-size',(x.f*o.tsz/100).toFixed(2)+'px','important');e.style.setProperty('line-height',(x.r*o.tlh/100).toFixed(3),'important');if(o.tfont&&window._FF[o.tfont])e.style.setProperty('font-family',window._FF[o.tfont],'important');if(o.tj&&/^(block|list-item)/.test(x.d))e.style.setProperty('text-align','justify','important')})};window._dgw=function(root){var w=document.createTreeWalker(root,NodeFilter.SHOW_TEXT,null),n,L=[];while((n=w.nextNode()))L.push(n);L.forEach(window._dgc)};window._dg=function(){var o=window._o;if(!(o.digits||o.ayah)||window._dgd)return;window._dgd=1;window._dgs();window._dgw(document.body);if(!window._dgo){window._dgo=new MutationObserver(function(ms){var o=window._o;if(!(o.digits||o.ayah))return;ms.forEach(function(m){if(m.type==='characterData')window._dgc(m.target);else m.addedNodes.forEach(function(n){if(n.nodeType===3)window._dgc(n);else if(n.nodeType===1)window._dgw(n)})})});window._dgo.observe(document.body,{childList:true,subtree:true,characterData:true})}};"
            + "setInterval(function(){try{var v=window._o.vsz,k=v+\'|\'+window._o.zoom;document.querySelectorAll(\'.result-hding\').forEach(function(h){if(h.dataset.vk===k||(v===100&&!h.dataset.vk))return;var L=[h].concat(Array.prototype.slice.call(h.querySelectorAll(\'*\'))).filter(function(e){return !/^_a(en|r)$/.test(e.className)});L.forEach(function(e){e.style.removeProperty(\'font-size\');e.style.removeProperty(\'line-height\')});if(v!==100){var B=L.map(function(e){var c=getComputedStyle(e),f=parseFloat(c.fontSize),l=parseFloat(c.lineHeight);return[f,l>0?l/f:0]});L.forEach(function(e,i){e.style.setProperty(\'font-size\',(B[i][0]*v/100).toFixed(2)+\'px\',\'important\');if(B[i][1])e.style.setProperty(\'line-height\',B[i][1].toFixed(3),\'important\')})}h.dataset.vk=k})}catch(e){}try{var g=window._o.mg,el=document.querySelector('main')||document.body;['padding-left','padding-right'].forEach(function(q){if(g){el.style.setProperty('box-sizing','border-box');el.style.setProperty(q,g+'px','important');el._mg=1}else if(el._mg)el.style.removeProperty(q)})}catch(e){}try{window._dg();window._dgs();window._dgf()}catch(e){}try{window._ds()}catch(e){}try{var bs=document.getElementById('_bds');if(!bs){bs=document.createElement('style');bs.id='_bds';document.head.appendChild(bs)}var bc='',V=window._o.vb,T=window._o.tb;if(V||T){var W=function(q,n){return q+'{-webkit-text-stroke-width:'+(n*0.0006).toFixed(4)+'em!important}'};bc=W('body,body *,body *::before,body *::after',T)+W('.result-hding,.result-hding *,.result-hding *::before,.result-hding *::after,#_vp,#_va',V)+W('#player-cont,#player-cont *,#player-cont *::before,#player-cont *::after,body ._aen,.result-hding ._aen',0)}if(bs.textContent!==bc)bs.textContent=bc}catch(e){}try{window._dt()}catch(e){}try{window._cw();window._auto()}catch(e){}window._p=document.getElementById('player-cont')||window._p;var p=window._p,H=innerHeight;if(!p||!p.isConnected){p=null;"
            + "document.querySelectorAll('body *').forEach(function(e){var c=getComputedStyle(e).position;if(c!=='fixed'&&c!=='absolute'&&c!=='sticky')return;"
            + "var r=e.getBoundingClientRect();if(!p&&r.width>innerWidth*.6&&r.height>40&&r.height<H*.45&&r.bottom>=H-120&&r.top>H*.4)p=e});window._p=p}"
            + "if(!p)return;var hide=window._o.noplayer;p.style.display=hide?'none':'';var h=(hide||!window._o.fit)?0:Math.max(0,Math.ceil(H-p.getBoundingClientRect().top));"
            + "var best=document.scrollingElement;document.querySelectorAll('body *').forEach(function(x){"
            + "if(!p.contains(x)&&/auto|scroll/.test(getComputedStyle(x).overflowY)&&x.clientHeight>H*.5&&(best===document.scrollingElement||x.scrollHeight>best.scrollHeight))best=x});"
            + "var de=document.documentElement,b=document.body,sh=window._sh||0;if(Math.abs(h-sh)>2){window._sh=h;"
            + "if(best===document.scrollingElement||best===b){var y=sh?b.scrollTop:de.scrollTop;"
            + "if(h){de.style.overflow='hidden';b.style.boxSizing='border-box';b.style.height=(H-h)+'px';b.style.overflowY='auto';b.scrollTop=y;if(!window._sf){window._sf=1;b.addEventListener('scroll',function(){window.dispatchEvent(new Event('scroll'))},{passive:true})}}"
            + "else{b.style.height='';b.style.overflowY='';b.style.boxSizing='';de.style.overflow='';de.scrollTop=y}}"
            + "else{if(best._om===undefined)best._om=best.style.maxHeight;"
            + "best.style.maxHeight=h?Math.max(100,H-h-Math.max(0,best.getBoundingClientRect().top))+'px':best._om}}},600);var P=HTMLMediaElement.prototype,play=P.play;"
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
            + "best.scrollTop=y},1500)}}");
    }

    Sheet mainSheet;
    Runnable reopen;

    void settings() {
        final Sheet s = new Sheet(this, "الإعدادات", on("night"));
        mainSheet = s;
        s.box.addView(s.label("أيام متتالية: " + prefs.getInt("streak", 1), 13, 0xFF8A948F));
        s.row("بحث في الإعدادات", "‹", () -> searchSheet());
        s.row("أكمل من حيث توقفت", "‹", () -> { s.d.dismiss(); books(); });
        s.row("خطة الختم", "‹", () -> { s.d.dismiss(); plan(); });
        s.section("الأقسام");
        String[] names = {"المتابعة والعلامات", "الخط والتنسيق", "عرض الآيات وأرقامها", "المظهر والتحكم", "الصوت", "التنزيل والورد اليومي", "البيانات والصيانة"};
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            s.row(names[i], "‹", () -> category(k, 0));
        }
        s.section("التحديث");
        s.row("تحديث التطبيق", AppUpdater.installedName(this), () -> updateSheet());
        s.show();
    }

    static final String[] CATS = {"المتابعة والعلامات", "الخط والتنسيق", "عرض الآيات وأرقامها", "المظهر والتحكم", "الصوت", "التنزيل والورد اليومي", "البيانات والصيانة"};

    void category(int cat, int y) {
        final Sheet s = new Sheet(this, CATS[cat], on("night"));
        reopen = () -> {
            int at = s.scrollY();
            s.d.dismiss();
            if (mainSheet != null) mainSheet.d.dismiss();
            settings();
            category(cat, at);
        };
        buildCategory(cat, s);
        s.show();
        s.scrollTo(y);
    }

    /** يبني صفوف قسم واحد داخل الورقة s (ويُستعمل أيضاً للبحث مع تصفية الصفوف). */
    void buildCategory(int cat, Sheet s) {
        s.cat = CATS[cat];
        if (cat == 0) {
        s.section("العلامات");
        mode(s, "حفظ عادي", false);
        mode(s, "حفظ متقدم (الصفحة وموضع الشرح)", true);
        s.section("المتابعة");
        sw(s, "حفظ تلقائي عند الخروج (الصفحة وموضع الشرح والصوت)", "autosave");
        android.widget.TextView[] sec = new android.widget.TextView[1];
        sec[0] = s.row("مدة الحفظ التلقائي (بالثواني)", autoSec() + " ث", () -> autoSecDialog(sec[0]));
        sw(s, "فتح آخر صفحة", "resume");
        sw(s, "حفظ موضع التمرير", "scroll");
        sw(s, "حفظ دقيقة الصوت", "audio");
        } else if (cat == 1) {
        s.section("الآيات");
        choice(s, "حجم خط الآيات", "vsz", new int[]{80, 90, 100, 110, 125, 140, 160, 180}, 100);
        choice(s, "تغليظ خط الآيات (0% = بدون)", "vbw", new int[]{0, 25, 50, 75, 100, 125, 150}, 0);
        s.section("الشرح");
        choice(s, "حجم خط الشرح", "tsz", new int[]{80, 90, 100, 110, 125, 140, 160, 180}, 100);
        choice(s, "تغليظ خط الشرح (0% = بدون)", "tbw", new int[]{0, 25, 50, 75, 100, 125, 150}, 0);
        choice(s, "تباعد أسطر الشرح", "tlh", new int[]{90, 100, 115, 130, 150, 175}, 100);
        android.widget.TextView[] tfv = new android.widget.TextView[1];
        tfv[0] = s.row("نوع خط الشرح", tfName(), () -> {
            Sheet m = new Sheet(this, "نوع خط الشرح", on("night"));
            m.section("اختر");
            String[][] fonts = {{"", "الخط الأصلي للموقع"}, {"sans", "خط النظام (بدون زوائد)"}, {"serif", "خط النظام (بزوائد)"}};
            for (String[] f : fonts)
                m.row(f[1], f[0].equals(prefs.getString("tfont", "")) ? "✓" : "", () -> {
                    prefs.edit().putString("tfont", f[0]).apply();
                    apply();
                    tfv[0].setText(tfName());
                    m.d.dismiss();
                });
            m.row("خط من ملف في الجهاز (ttf / otf)", prefs.getString("tfont", "").equals("custom") ? "✓" : "", () -> {
                m.d.dismiss();
                pick(Intent.ACTION_OPEN_DOCUMENT, 13);
            });
            m.show();
        });
        sw(s, "ضبط الشرح على عرض الشاشة (محاذاة الطرفين)", "tjust");
        int[] mgs = {0, 8, 14, 20, 28};
        String[] mgn = {"الأصلية", "صغيرة", "متوسطة", "كبيرة", "كبيرة جداً"};
        int cur = java.util.Arrays.binarySearch(mgs, prefs.getInt("mg", 14));
        android.widget.TextView[] mgv = new android.widget.TextView[1];
        mgv[0] = s.row("الهوامش الجانبية", mgn[cur < 0 ? 2 : cur], () -> {
            Sheet m = new Sheet(this, "الهوامش الجانبية", on("night"));
            m.section("المسافة بين النص وحافة الشاشة");
            for (int i = 0; i < mgs.length; i++) {
                final int k = i;
                m.row(mgn[i], mgs[i] == prefs.getInt("mg", 14) ? "✓" : "", () -> {
                    prefs.edit().putInt("mg", mgs[k]).apply();
                    apply();
                    mgv[0].setText(mgn[k]);
                    m.d.dismiss();
                });
            }
            m.show();
        });
        s.section("عام");
        choice(s, "تكبير الصفحة كلها", "zoom", new int[]{80, 100, 120, 140, 170});
        android.widget.TextView[] ui = new android.widget.TextView[1];
        ui[0] = s.row("حجم خط الإعدادات والقوائم", prefs.getInt("usz", 100) + "%", () -> {
            Sheet m = new Sheet(this, "حجم خط الإعدادات والقوائم", on("night"));
            m.section("اختر");
            for (int n : new int[]{85, 100, 115, 130, 150})
                m.row(n + "%", n == prefs.getInt("usz", 100) ? "✓" : "", () -> {
                    prefs.edit().putInt("usz", n).apply();
                    apply();
                    m.d.dismiss();
                    reopen.run();
                });
            m.show();
        });
        } else if (cat == 2) {
        s.section("العرض");
        sw(s, "عرض الشرح تحت كل آية", "under");
        android.widget.TextView[] vm = new android.widget.TextView[1];
        vm[0] = s.row("عرض الآية مع الشرح", VMODES[vmode()], () -> {
            Sheet m = new Sheet(this, "عرض الآية مع الشرح", on("night"));
            m.section("اختر الوضع المناسب");
            for (int i = 0; i < VMODES.length; i++) {
                final int k = i;
                m.row(VMODES[i], k == vmode() ? "✓" : "", () -> {
                    prefs.edit().putInt("vmode", k).apply();
                    apply();
                    vm[0].setText(VMODES[k]);
                    m.d.dismiss();
                });
            }
            m.show();
        });
        choice(s, "ارتفاع الآية (مثبتة أو منبثقة)", "pinh", new int[]{20, 30, 40, 50}, 30);
        s.section("الأرقام");
        sw(s, "الأرقام العادية (1 2 3) بدل (١ ٢ ٣)", "digits");
        sw(s, "أرقام الآيات داخل نص القرآن عادية (۝24)", "ayah");
        choice(s, "حجم الدائرة", "rsz", new int[]{60, 70, 80, 90, 100, 115, 130, 150, 175}, 100);
        choice(s, "تكبير دائرة الأرقام من 100 فأكثر (3 خانات)", "r3", new int[]{100, 110, 120, 130, 145, 160, 180}, 120);
        choice(s, "حجم الرقم داخل الدائرة (100% = تلقائي)", "asz2", new int[]{70, 80, 90, 100, 110, 125, 140}, 100);
        choice(s, "ارتفاع الرقم داخل الدائرة", "ash", new int[]{-30, -20, -10, 0, 10, 20, 30}, 0);
        } else if (cat == 3) {
        s.section("أوضاع قراءة جاهزة");
        for (int i = 0; i < PRESETS.length; i++) {
            final int k = i;
            s.row(PRESETS[i], "‹", () -> preset(k));
        }
        s.section("المظهر");
        s.row("لون الخلفية", Theme.NAMES[Theme.get(prefs)], () -> {
            Sheet m = new Sheet(this, "لون الخلفية", on("night"));
            m.section("اختر ما يريح عينيك");
            for (int i = 0; i < Theme.NAMES.length; i++) {
                final int k = i;
                android.widget.TextView v = m.row(Theme.NAMES[i], k == Theme.get(prefs) ? "✓ أبجد" : "أبجد", () -> {
                    prefs.edit().putInt("theme", k).putBoolean("night", k >= Theme.FIRST_DARK).apply();
                    apply();
                    m.d.dismiss();
                    reopen.run();
                });
                v.setBackgroundColor(android.graphics.Color.parseColor(Theme.BG[i]));
                v.setTextColor(android.graphics.Color.parseColor(Theme.FG[i]));
                v.setPadding(24, 12, 24, 12);
            }
            m.show();
        });
        sw(s, "إبقاء الشاشة مضاءة", "keepOn");
        s.section("الأشرطة والأزرار");
        sw(s, "الشريط السفلي", "bar");
        sw(s, "إخفاء الشريط أثناء التمرير", "hide");
        sw(s, "زر موضع الشرح", "follow");
        sw(s, "ورد اليوم في الشاشة الرئيسية", "wirdbar");
        s.section("التحكم");
        sw(s, "قفل التمرير والتنقل", "lock");
        } else if (cat == 4) {
        s.section("التشغيل");
        choice(s, "سرعة الصوت", "rate", new int[]{75, 100, 125, 150, 200});
        s.row("مؤقت الإيقاف", "‹", () -> {
            Sheet m = new Sheet(this, "مؤقت الإيقاف", on("night"));
            m.section("إيقاف الصوت بعد");
            for (int min : new int[]{0, 10, 20, 30, 60})
                m.row(min == 0 ? "بدون مؤقت" : min + " دقيقة", "", () -> {
                    timer.removeCallbacks(sleep);
                    if (min > 0) timer.postDelayed(sleep, min * 60000L);
                    m.d.dismiss();
                    toast("تم");
                });
            m.show();
        });
        sw(s, "تشغيل الصوت في الخلفية", "background");
        s.section("شريط الصوت");
        sw(s, "إخفاء شريط الصوت في الموقع", "noplayer");
        sw(s, "منع شريط الصوت من تغطية النص", "fit");
        s.section("تكرار للحفظ");
        s.row("بداية المقطع (الآن)", "‹", () -> repMark(true));
        s.row("نهاية المقطع (الآن) وبدء التكرار", "‹", () -> repMark(false));
        s.row("إيقاف التكرار", "✕", () -> repRun("r.on=false;r.st=0;return 0"));
        android.widget.TextView[] rn = new android.widget.TextView[1];
        rn[0] = s.row("عدد مرات التكرار", repName(repN()), () -> {
            Sheet m = new Sheet(this, "عدد مرات التكرار", on("night"));
            m.section("اختر");
            for (int n : REP_COUNTS)
                m.row(repName(n), n == repN() ? "✓" : "", () -> {
                    prefs.edit().putInt("repn", n).apply();
                    rn[0].setText(repName(n));
                    m.d.dismiss();
                });
            m.show();
        });
        sw(s, "زر التكرار في الشريط السفلي", "repbtn");
        } else if (cat == 5) {
        s.section("دون إنترنت");
        s.row("تنزيل هذه السورة", "‹", () -> { s.d.dismiss(); Offline.save(this, web); });
        java.io.File[] saved = Offline.root(this).listFiles();
        s.row("إدارة التنزيلات", (saved == null ? 0 : saved.length) + " • " + Offline.mb(Offline.size(Offline.root(this))),
            () -> { s.d.dismiss(); Offline.list(this, on("night")); });
        s.section("التذكير");
        sw(s, "التذكير", "remind");
        android.widget.TextView[] time = new android.widget.TextView[1];
        time[0] = s.row("وقت التذكير", clock(), () -> new TimePickerDialog(this, (v, h, m) -> {
            prefs.edit().putInt("hour", h).putInt("minute", m).apply();
            Reminder.schedule(this);
            time[0].setText(clock());
        }, prefs.getInt("hour", 20), prefs.getInt("minute", 0), true).show());
        } else if (cat == 6) {
        s.section("النسخ الاحتياطي");
        s.row("النسخ التلقائي", prefs.contains("autouri") ? "مفعّل" : "اختر ملفاً", () -> {
            if (prefs.contains("autouri")) { prefs.edit().remove("autouri").apply(); toast("تم الإيقاف"); reopen.run(); }
            else { s.d.dismiss(); pick(Intent.ACTION_CREATE_DOCUMENT, 12); }
        });
        s.row("تصدير نسخة احتياطية", "‹", () -> pick(Intent.ACTION_CREATE_DOCUMENT, 10));
        s.row("استعادة نسخة احتياطية", "‹", () -> pick(Intent.ACTION_OPEN_DOCUMENT, 11));
        s.section("الصيانة");
        s.row("حذف كل العلامات", "‹", () -> new AlertDialog.Builder(this).setTitle("حذف كل العلامات؟")
            .setPositiveButton("حذف", (d, w) -> store(new JSONArray())).setNegativeButton("إلغاء", null).show());
        s.row("مسح ذاكرة الموقع", "‹", () -> {
            web.clearCache(true);
            WebStorage.getInstance().deleteAllData();
            prefs.edit().remove("last").apply();
            web.loadUrl(HOME);
            s.d.dismiss();
        });
        s.row("تحديث الصفحة", "‹", () -> { web.reload(); s.d.dismiss(); });
        s.row("تقرير التشخيص (نسخ)", "‹", () -> { s.d.dismiss(); report(); });
        s.row("إعادة الإعدادات للوضع الافتراضي", "↻", () -> resetLook());
        }
    }

    String updateUrl() { return prefs.getString("updurl", AppUpdater.defaultUrl(this)); }

    void updateSheet() {
        Sheet s = new Sheet(this, "تحديث التطبيق", on("night"));
        buildUpdate(s);
        s.show();
    }

    void buildUpdate(Sheet s) {
        s.cat = "تحديث التطبيق";
        s.section("الإصدار المثبَّت " + AppUpdater.installedName(this));
        sw(s, "فحص التحديث تلقائياً كل يوم", "autoupd");
        s.row("التحقق من تحديث", "‹", () -> { s.d.dismiss(); checkUpdate(); });
        s.row("تثبيت آخر ملف منزَّل", "‹", () -> AppUpdater.install(this));
        s.row("رابط التحديث (مستودع GitHub)", "‹", () -> {
            android.widget.EditText in = new android.widget.EditText(this);
            in.setText(updateUrl());
            in.setHint("https://github.com/user/repo");
            new AlertDialog.Builder(this).setTitle("رابط التحديث").setView(in)
                .setPositiveButton("حفظ", (d, w) -> prefs.edit().putString("updurl", in.getText().toString().trim()).apply())
                .setNeutralButton("الافتراضي", (d, w) -> prefs.edit().remove("updurl").apply())
                .setNegativeButton("إلغاء", null).show();
        });
        s.row("حذف ملفات التحديث", "‹", () -> toast(AppUpdater.deleteDownloaded(this) ? "تم الحذف" : "تعذر الحذف"));
    }

    void checkUpdate() {
        if (UpdateService.active) { updateProgress(); return; }
        toast("جارٍ التحقق…");
        AppUpdater.check(this, updateUrl(), (r, error) -> {
            if (isFinishing()) return;
            if (error != null) {
                new AlertDialog.Builder(this).setTitle("تعذر التحقق").setMessage(error).setPositiveButton("حسناً", null).show();
            } else if (!r.newer) {
                toast("لديك أحدث إصدار");
            } else {
                new AlertDialog.Builder(this).setTitle("يتوفر تحديث " + r.name).setMessage(r.changes)
                    .setPositiveButton("تنزيل وتثبيت", (d, w) -> {
                        UpdateService.start(this, r);
                        updateProgress();
                    })
                    .setNegativeButton("لاحقاً", null).show();
            }
        });
    }

    void updateProgress() {
        android.widget.ProgressBar p = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        p.setPadding(48, 24, 48, 0);
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle("تنزيل التحديث").setView(p)
            .setPositiveButton("إخفاء", null)
            .setNegativeButton("إلغاء التنزيل", (d, w) -> UpdateService.cancel(this))
            .create();
        UpdateService.Listener l = new UpdateService.Listener() {
            public void onProgress(long done, long total) {
                if (total > 0) p.setProgress((int) (done * 100 / total));
            }
            public void onDone(String error) {
                if (isFinishing()) return;
                dlg.dismiss();
                if (error == null) AppUpdater.install(MainActivity.this);
                else if (!AppUpdater.CANCELLED.equals(error)) toast(error);
            }
        };
        UpdateService.setListener(l);
        dlg.setOnDismissListener(d -> UpdateService.clearListener(l));
        dlg.show();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (UpdateService.A_INSTALL.equals(intent.getAction())) AppUpdater.install(this);
        else if (UpdateCheck.A_CHECK.equals(intent.getAction())) checkUpdate();
    }

    String tfName() {
        switch (prefs.getString("tfont", "")) {
            case "sans": return "خط النظام";
            case "serif": return "خط النظام (بزوائد)";
            case "custom": return "ملف مخصص";
            default: return "الأصلي";
        }
    }

    String clock() {
        return String.format(java.util.Locale.US, "%02d:%02d", prefs.getInt("hour", 20), prefs.getInt("minute", 0));
    }

    void sw(Sheet s, String title, String key) {
        s.toggle(title, on(key), c -> {
            prefs.edit().putBoolean(key, c).apply();
            apply();
            if (key.equals("remind")) Reminder.schedule(this);
            if (key.equals("autoupd")) UpdateCheck.schedule(this);
            if (key.equals("digits") || key.equals("ayah") || key.equals("under")) web.reload();
        });
    }

    void choice(Sheet s, String title, String key, int[] values) { choice(s, title, key, values, 100); }

    void choice(Sheet s, String title, String key, int[] values, int def) {
        android.widget.TextView[] shown = new android.widget.TextView[1];
        shown[0] = s.row(title, prefs.getInt(key, def) + "%", () -> {
            Sheet m = new Sheet(this, title, on("night"));
            m.section("اختر");
            for (int n : values)
                m.row(n + "%", n == prefs.getInt(key, def) ? "✓" : "", () -> {
                    prefs.edit().putInt(key, n).apply();
                    apply();
                    shown[0].setText(n + "%");
                    m.d.dismiss();
                });
            m.show();
        });
    }

    void pick(String action, int code) {
        Intent i = new Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        if (code != 11) i.putExtra(Intent.EXTRA_TITLE, "tafsir-backup.json");
        startActivityForResult(i, code);
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        try {
            if (code == 13) {
                try (java.io.InputStream in = getContentResolver().openInputStream(data.getData());
                     java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(getFilesDir(), "tfont"))) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                prefs.edit().putString("tfont", "custom").putLong("tcv", System.currentTimeMillis()).apply();
                apply();
                toast("تم");
                return;
            }
            if (code == 12) {
                getContentResolver().takePersistableUriPermission(data.getData(), Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                prefs.edit().putString("autouri", data.getData().toString()).apply();
                backup(data.getData());
            } else if (code == 10) {
                backup(data.getData());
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
                    if (k.equals("autouri")) continue;
                    if (k.equals("day")) { e.putLong(k, o.getLong(k)); continue; }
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
        autoMs = autoSec() * 1000L;
        timer.removeCallbacks(autoTick);
        timer.postDelayed(autoTick, autoMs);
        long day = (System.currentTimeMillis() + java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis())) / 86400000L;
        long last = prefs.getLong("day", 0);
        updateWird();
        timer.postDelayed(this::trackPage, 4000);
        if (day != last) prefs.edit().putLong("day", day)
            .putInt("streak", day == last + 1 ? prefs.getInt("streak", 0) + 1 : 1).apply();
    }

    @Override
    protected void onStop() {
        super.onStop();
        autoSave();
        timer.removeCallbacks(autoTick);
        if (on("background") && !isFinishing()) { autoMs = Math.max(autoSec(), 60) * 1000L; timer.postDelayed(autoTick, autoMs); }
        if (prefs.contains("autouri")) {
            try { backup(android.net.Uri.parse(prefs.getString("autouri", ""))); }
            catch (Exception e) { toast("تعذر النسخ التلقائي"); }
        }
        if (on("background") && !isFinishing()) {
            Intent i = new Intent(this, PlayService.class);
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        } else js("if(window._m)window._m.pause()");
    }

    @Override
    protected void onDestroy() {
        stopService(new Intent(this, PlayService.class));
        timer.removeCallbacks(sleep);
        timer.removeCallbacks(autoTick);
        current = null;
        web.destroy();
        super.onDestroy();
    }

    void keepOn(boolean on) {
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    void night() { web.evaluateJavascript(Theme.script(Theme.get(prefs)), null); }

    JSONArray marks() {
        try { return new JSONArray(prefs.getString("marks", "[]")); }
        catch (JSONException e) { return new JSONArray(); }
    }

    void store(JSONArray a) { prefs.edit().putString("marks", a.toString()).apply(); }

    void mode(Sheet s, String title, boolean advanced) {
        s.row(title, on("advanced") == advanced ? "✓" : "", () -> {
            prefs.edit().putBoolean("advanced", advanced).apply();
            reopen.run();
        });
    }

    void quickMark() {
        web.evaluateJavascript("(function(){var m=window._m;if(!m)return null;var ok=window._cw&&window._cw(),c=window._cur,a=Math.floor(m.currentTime);"
            + "if(!c||!c.isConnected||(!ok&&Math.abs(m.currentTime-(window._ct||0))>8))return{u:location.href,id:'',s:'',w:'',i:-1,a:a,src:m.currentSrc};"
            + "var b=c;while(b.parentElement&&b.textContent.trim().length<40)b=b.parentElement;"
            + "return{u:location.href,id:c.getAttribute('data-source-word-id')||'',s:b.textContent.trim().slice(0,160),w:c.textContent.trim(),"
            + "i:Array.prototype.indexOf.call(b.querySelectorAll('*'),c),a:Math.floor(m.currentTime),src:m.currentSrc}})()", value -> {
                if ("null".equals(value)) { toast("لم يبدأ الشرح، استعمل الحفظ العادي أو شغّل الصوت"); return; }
                try {
                    JSONObject o = new JSONObject(value);
                    String d = new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.US).format(new java.util.Date());
                    String word = o.optString("w");
                    String at = time(o.optInt("a"));
                    String head = word.length() > 30 ? word.substring(0, 30) + "…" : word;
                    o.put("t", "عند: " + (head.isEmpty() ? at : head + " (" + at + ")")).put("d", d);
                    store(marks().put(o));
                    toast(head.isEmpty() ? "حُفظ وقت الصوت " + at + " فقط، تعذر تحديد الكلمة" : "حُفظ: " + head + " عند " + at);
                } catch (JSONException e) { toast("تعذر الحفظ"); }
            });
    }

    void addMark() {
        web.evaluateJavascript("(function(){var s=String(getSelection()).trim();"
            + "[.25,.35,.45,.55].forEach(function(y){if(s)return;var e=document.elementFromPoint(innerWidth/2,innerHeight*y);"
            + "var t=e&&e.innerText&&e.innerText.trim();if(t&&t.length>15&&t.length<1500)s=t});"
            + "var m=window._m;return{u:location.href,s:s.slice(0,160),a:m?Math.floor(m.currentTime):0,src:m?m.currentSrc:''}})()", value -> {
                try {
                    JSONObject o = new JSONObject(value);
                    String snip = o.optString("s").replaceAll("\\s+", " ");
                    o.put("t", snip.length() > 30 ? snip.substring(0, 30) + "…" : snip.isEmpty() ? "علامة" : snip);
                    o.put("d", new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.US).format(new java.util.Date()));
                    edit(marks(), -1, o);
                } catch (JSONException e) { toast("انتظر اكتمال تحميل الصفحة"); }
            });
    }

    void edit(JSONArray a, int index, JSONObject o) {
        android.widget.LinearLayout box = new android.widget.LinearLayout(this);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(48, 16, 48, 0);
        android.widget.EditText name = new android.widget.EditText(this);
        name.setHint("اسم العلامة");
        name.setText(o.optString("t"));
        android.widget.EditText note = new android.widget.EditText(this);
        note.setHint("ملاحظة (اختياري)");
        note.setText(o.optString("n"));
        box.addView(name);
        box.addView(note);
        android.widget.Spinner sp = new android.widget.Spinner(this);
        sp.setAdapter(new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, FOLDERS));
        sp.setSelection(o.optInt("f"));
        box.addView(sp);
        new AlertDialog.Builder(this).setTitle(index < 0 ? "علامة جديدة" : "تعديل العلامة").setView(box)
            .setPositiveButton("حفظ", (d, w) -> {
                try {
                    o.put("t", name.getText().toString()).put("n", note.getText().toString()).put("f", sp.getSelectedItemPosition());
                    if (index < 0) a.put(o); else a.put(index, o);
                    store(a);
                    toast("تم الحفظ");
                } catch (JSONException e) { toast("تعذر الحفظ"); }
            }).setNegativeButton("إلغاء", null).show();
    }

    String time(int sec) {
        return String.format(java.util.Locale.US, "%d:%02d", sec / 60, sec % 60);
    }

    void jump(JSONObject o) {
        js("(function(o){if(o.src&&o.a){localStorage.setItem('_t'+o.src,o.a);var m=window._m;if(m&&m.currentSrc===o.src)m.currentTime=o.a}"
            + "var k=(o.s||'').replace(/\\s+/g,'').slice(0,50),n=0;if(!k)return;"
            + "function go(){var q0=o.id&&document.querySelector('[data-source-word-id=\"'+o.id+'\"]');if(q0){window._cur=q0;q0.scrollIntoView({block:'center'});q0.style.outline='3px solid #3E8E74';setTimeout(function(){q0.style.outline=''},3000);return}var best,len=1e9;document.querySelectorAll('body *').forEach(function(e){"
            + "var t=e.textContent.replace(/\\s+/g,'');if(t.length<len&&t.indexOf(k)>=0){best=e;len=t.length}});"
            + "if(best){if(o.w){var f=o.s.replace(/\\s+/g,'');while(best.parentElement&&best.textContent.replace(/\\s+/g,'').indexOf(f)<0)best=best.parentElement;"
            + "var q=best.querySelectorAll('*'),c=q[o.i];if(!c||c.textContent.trim()!==o.w)c=Array.prototype.find.call(q,function(x){return x.textContent.trim()===o.w});"
            + "if(c)best=c;window._cur=best}best.scrollIntoView({block:'center'});best.style.outline='3px solid #3E8E74';"
            + "setTimeout(function(){best.style.outline=''},3000)}else if(++n<10)setTimeout(go,800)}"
            + "setTimeout(go,2000)})(" + o.toString() + ")");
    }

    void showMarks() {
        Sheet s = new Sheet(this, "العلامات (" + marks().length() + ")", on("night"));
        android.widget.EditText search = new android.widget.EditText(this);
        search.setHint("ابحث في العلامات");
        search.setSingleLine(true);
        search.setTextColor(Sheet.text(on("night")));
        search.setHintTextColor(0xFF8A948F);
        s.box.addView(search);
        s.section("المجلد");
        android.widget.TextView[] chosen = new android.widget.TextView[1];
        chosen[0] = s.row("عرض", folder.isEmpty() ? "الكل" : folder, () -> {
            int next = folder.isEmpty() ? 0 : java.util.Arrays.asList(FOLDERS).indexOf(folder) + 1;
            folder = next < FOLDERS.length ? FOLDERS[next] : "";
            s.d.dismiss();
            showMarks();
        });
        android.widget.LinearLayout list = new android.widget.LinearLayout(this);
        list.setOrientation(android.widget.LinearLayout.VERTICAL);
        s.box.addView(list);
        fill(s, list, "");
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) { fill(s, list, c.toString().trim()); }
            public void afterTextChanged(android.text.Editable e) {}
        });
        s.show();
    }

    void fill(Sheet s, android.widget.LinearLayout list, String query) {
        list.removeAllViews();
        JSONArray a = marks();
        for (int i = a.length() - 1; i >= 0; i--) {
            final int index = i;
            JSONObject o = a.optJSONObject(i);
            if (!(o.optString("t") + o.optString("s") + o.optString("n")).contains(query)) continue;
            int f = o.optInt("f");
            if (!folder.isEmpty() && !folder.equals(FOLDERS[f])) continue;
            android.widget.LinearLayout card = new android.widget.LinearLayout(this);
            card.setOrientation(android.widget.LinearLayout.VERTICAL);
            card.setPadding(s.dp(16), s.dp(12), s.dp(16), s.dp(8));
            card.setBackground(Sheet.round(Sheet.surface(s.dark), s.dp(16)));
            android.widget.TextView title = s.label(o.optString("t"), 17, Sheet.text(s.dark));
            title.setTypeface(null, android.graphics.Typeface.BOLD);
            title.setTextColor(COLORS[f]);
            card.addView(title);
            card.addView(s.label(FOLDERS[f], 12, COLORS[f]));
            if (!o.optString("s").isEmpty()) {
                android.widget.TextView snip = s.label(o.optString("s"), 14, 0xFF8A948F);
                snip.setMaxLines(2);
                snip.setEllipsize(android.text.TextUtils.TruncateAt.END);
                card.addView(snip);
            }
            if (!o.optString("n").isEmpty()) card.addView(s.label("📝 " + o.optString("n"), 14, Sheet.text(s.dark)));
            String info = o.optString("d");
            if (o.optInt("a") > 0) info += "  •  الصوت " + time(o.optInt("a"));
            card.addView(s.label(info, 12, 0xFF8A948F));
            android.widget.LinearLayout actions = new android.widget.LinearLayout(this);
            android.widget.TextView change = s.label("تعديل", 14, 0xFF3E8E74);
            change.setPadding(0, s.dp(10), s.dp(12), s.dp(6));
            change.setOnClickListener(v -> { s.d.dismiss(); edit(marks(), index, marks().optJSONObject(index)); });
            android.widget.TextView del = s.label("حذف", 14, 0xFFC0392B);
            del.setPadding(s.dp(12), s.dp(10), s.dp(12), s.dp(6));
            del.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("حذف العلامة؟")
                .setPositiveButton("حذف", (d, w) -> { JSONArray m = marks(); m.remove(index); store(m); fill(s, list, query); })
                .setNegativeButton("إلغاء", null).show());
            actions.addView(change);
            actions.addView(del);
            card.addView(actions);
            card.setOnClickListener(v -> {
                s.d.dismiss();
                if (o.optString("u").equals(web.getUrl())) jump(o);
                else { pending = o; web.loadUrl(o.optString("u")); }
            });
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = s.dp(10);
            list.addView(card, lp);
        }
        if (list.getChildCount() == 0) list.addView(s.label("لا توجد علامات", 14, 0xFF8A948F));
    }

    void backup(Uri uri) throws java.io.IOException {
        try (java.io.OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
            out.write(new JSONObject(prefs.getAll()).toString().getBytes("UTF-8"));
        }
    }

    JSONObject bookMap() {
        try { return new JSONObject(prefs.getString("books", "{}")); }
        catch (JSONException e) { return new JSONObject(); }
    }

    void remember(String url, String title) {
        if (url == null || !url.startsWith(HOME)) return;
        Uri u = Uri.parse(url);
        String key = !u.getPathSegments().isEmpty() ? u.getPathSegments().get(0)
            : u.getFragment() != null ? u.getFragment().replaceFirst("^/", "").split("/")[0] : "";
        if (key.isEmpty()) return;
        try {
            prefs.edit().putString("books", bookMap().put(key, new JSONObject().put("u", url)
                .put("t", title == null || title.isEmpty() ? key : title)).toString()).apply();
        } catch (JSONException e) { log.append(e.getMessage()); }
    }

    void books() {
        Sheet s = new Sheet(this, "أكمل من حيث توقفت", on("night"));
        JSONObject all = bookMap();
        s.section(all.length() == 0 ? "افتح تفسيراً ليظهر هنا" : "التفاسير");
        for (java.util.Iterator<String> it = all.keys(); it.hasNext(); ) {
            String key = it.next();
            JSONObject b = all.optJSONObject(key);
            s.row(b.optString("t"), key, () -> { s.d.dismiss(); web.loadUrl(b.optString("u")); });
        }
        s.show();
    }

    int today() {
        long now = System.currentTimeMillis();
        return (int) ((now + java.util.TimeZone.getDefault().getOffset(now)) / 86400000L);
    }

    android.widget.LinearLayout stat(Sheet s, String num, String caption, int color) {
        android.widget.LinearLayout c = new android.widget.LinearLayout(this);
        c.setOrientation(android.widget.LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        android.widget.TextView n = s.label(num, 22, color);
        n.setTypeface(null, android.graphics.Typeface.BOLD);
        n.setGravity(Gravity.CENTER);
        android.widget.TextView t = s.label(caption, 12, 0xFF8A948F);
        t.setGravity(Gravity.CENTER);
        c.addView(n);
        c.addView(t);
        return c;
    }

    // ---------- خطة الختم وورد اليوم ----------

    /** عدد صفحات التفسير المفتوح (يُقرأ من مشغّل الموقع، مثل 49/668)، وإلا 604 صفحة. */
    int total() {
        int t = prefs.getInt("ptotal", 604);
        return t >= 100 && t <= 5000 ? t : 604;
    }

    /** يثبّت بداية اليوم كي يبقى ورد اليوم ثابتاً (من صفحة كذا إلى كذا) أثناء القراءة. */
    void rollDay() {
        if (prefs.getInt("days", 0) <= 0) return;
        int t = today();
        if (prefs.getInt("bday", -1) != t)
            prefs.edit().putInt("bday", t).putInt("base", Math.min(total(), prefs.getInt("done", 0))).apply();
    }

    /** {من، إلى، أُنجز اليوم (0/1)، أتمّ الختم (0/1)، المنجز، بداية اليوم، حصة اليوم} أو null بلا خطة. */
    int[] wird() {
        int days = prefs.getInt("days", 0);
        if (days <= 0) return null;
        rollDay();
        int total = total(), today = today();
        int done = Math.max(0, Math.min(total, prefs.getInt("done", 0)));
        int base = Math.min(done, Math.max(0, prefs.getInt("base", done)));
        int elapsed = Math.max(0, today - prefs.getInt("start", today));
        int left = Math.max(1, days - elapsed);
        int daily = Math.max(0, (total - base + left - 1) / left);
        int to = Math.min(total, base + daily);
        boolean fin = done >= total;
        return new int[]{base + 1, to, (fin || done >= to) ? 1 : 0, fin ? 1 : 0, done, base, daily};
    }

    /** شريط ورد اليوم فوق الشريط السفلي: من أي صفحة تبدأ وإلى أين تنتهي وكم أنجزت. */
    void updateWird() {
        if (wirdBar == null) return;
        int[] w = on("wirdbar") ? wird() : null;
        if (w == null) { wirdBar.setVisibility(View.GONE); return; }
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        if (w[3] == 1) sb.append("🎉 أتممت الختم");
        else {
            if (w[2] == 1) sb.append("✓ أنهيت ورد اليوم");
            else sb.append("ورد اليوم: من صفحة " + w[0] + " إلى صفحة " + w[1]);
            int at = sb.length();
            if (w[2] == 1) sb.append("\nكان من صفحة " + w[0] + " إلى صفحة " + w[1]);
            else sb.append("\nأنت الآن في صفحة " + (w[4] + 1) + " • بقي " + (w[1] - w[4]) + " صفحة • " + (w[6] > 0 ? Math.min(100, (w[4] - w[5]) * 100 / w[6]) : 0) + "%");
            sb.setSpan(new android.text.style.RelativeSizeSpan(0.82f), at, sb.length(), 0);
        }
        wirdBar.setText(sb);
        wirdBar.setBackgroundColor(w[2] == 1 ? 0xFF3E8E74 : Sheet.GREEN);
        wirdBar.setTextSize(barText() + 3);
        wirdBar.setVisibility(View.VISIBLE);
    }

    // يقرأ رقم الصفحة الحالية وعدد الصفحات من مشغّل الموقع (مثل «ص 49/668»)
    static final String PAGE_JS = "(function(){var p=document.getElementById('player-cont')||window._p,t=p?p.textContent:'',"
        + "m=/ص\\s*([\\d٠-٩]+)\\s*\\/\\s*([\\d٠-٩]+)/.exec(t)||/([\\d٠-٩]+)\\s*\\/\\s*([\\d٠-٩]{3,4})/.exec(t);if(!m)return null;"
        + "var n=function(x){return parseInt(x.replace(/[٠-٩]/g,function(d){return d.charCodeAt(0)-1632}),10)};return[n(m[1]),n(m[2])]})()";

    /** يحسب تقدّم الورد تلقائياً: الصفحات التي قبل الصفحة المفتوحة تُعدّ مقروءة. */
    void trackPage() {
        if (web == null || prefs.getInt("days", 0) <= 0 || !on("wirdauto")) return;
        web.evaluateJavascript(PAGE_JS, v -> {
            if (v == null || "null".equals(v)) return;
            try {
                JSONArray a = new JSONArray(v);
                int p = a.getInt(0), t = a.getInt(1);
                if (t < 100 || p < 1 || p > t) return;
                SharedPreferences.Editor e = prefs.edit();
                boolean ch = false;
                if (prefs.getInt("ptotal", 604) != t) { e.putInt("ptotal", t); ch = true; }
                rollDay();
                if (p - 1 > prefs.getInt("done", 0)) { e.putInt("done", Math.min(t, p - 1)); ch = true; }
                if (ch) { e.apply(); updateWird(); }
            } catch (JSONException x) { }
        });
    }

    void confirmPlan(Sheet s, int n) {
        int per = (total() + n - 1) / n;
        new AlertDialog.Builder(this).setTitle("بدء خطة ختم في " + n + " يوماً؟")
            .setMessage("ورد اليوم نحو " + per + " صفحة من " + total() + ".")
            .setPositiveButton("ابدأ", (d, w) -> {
                prefs.edit().putInt("days", n).putInt("start", today()).putInt("done", 0)
                    .putInt("base", 0).putInt("bday", today()).apply();
                s.d.dismiss();
                plan();
            }).setNegativeButton("إلغاء", null).show();
    }

    void plan() {
        updateWird();
        final Sheet s = new Sheet(this, "خطة الختم", on("night"));
        final int total = total(), today = today();
        final int days = prefs.getInt("days", 0);
        final int[] w = wird();
        if (days > 0 && w != null) {
            final int done = w[4], base = w[5], daily = w[6], to = w[1];
            final boolean dt = w[2] == 1, fin = w[3] == 1;
            int elapsed = Math.max(0, today - prefs.getInt("start", today));
            int remaining = total - done;
            int planned = (int) Math.round(total * (double) Math.min(days, elapsed + 1) / days);
            int diff = done - planned;
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.US);
            f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            String end = f.format(new java.util.Date((long) (prefs.getInt("start", today) + days - 1) * 86400000L));

            android.widget.LinearLayout card = new android.widget.LinearLayout(this);
            card.setOrientation(android.widget.LinearLayout.VERTICAL);
            card.setPadding(s.dp(16), s.dp(14), s.dp(16), s.dp(14));
            card.setBackground(Sheet.round(Sheet.surface(s.dark), s.dp(18)));
            card.addView(s.label("ختم في " + days + " يوماً • اليوم " + Math.min(days, elapsed + 1) + " من " + days, 15, Sheet.text(s.dark)));
            android.widget.ProgressBar pb = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            pb.setMax(total);
            pb.setProgress(done);
            pb.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFF3E8E74));
            android.widget.LinearLayout.LayoutParams bp = new android.widget.LinearLayout.LayoutParams(-1, s.dp(12));
            bp.topMargin = s.dp(10);
            card.addView(pb, bp);
            android.widget.TextView pct = s.label(done * 100 / total + "%  (" + done + " من " + total + " صفحة)", 14, 0xFF3E8E74);
            pct.setPadding(0, s.dp(6), 0, s.dp(10));
            card.addView(pct);
            android.widget.LinearLayout stats = new android.widget.LinearLayout(this);
            stats.addView(stat(s, String.valueOf(done), "صفحة منجزة", 0xFF3E8E74), new android.widget.LinearLayout.LayoutParams(0, -2, 1));
            stats.addView(stat(s, String.valueOf(remaining), "صفحة متبقية", 0xFFD98E04), new android.widget.LinearLayout.LayoutParams(0, -2, 1));
            stats.addView(stat(s, String.valueOf(Math.max(0, days - elapsed - (dt ? 1 : 0))), "يوم متبقٍ", 0xFF3B73C4), new android.widget.LinearLayout.LayoutParams(0, -2, 1));
            card.addView(stats);
            if (fin) {
                android.widget.TextView t = s.label("🎉 أتممت الختم، بارك الله فيك", 16, 0xFF3E8E74);
                t.setPadding(0, s.dp(12), 0, 0);
                card.addView(t);
            } else {
                android.widget.TextView t = s.label(dt ? "✓ أنهيت ورد اليوم" : "ورد اليوم: " + daily + " صفحة", 17, dt ? 0xFF3E8E74 : Sheet.text(s.dark));
                t.setTypeface(null, android.graphics.Typeface.BOLD);
                t.setPadding(0, s.dp(12), 0, 0);
                card.addView(t);
                android.widget.TextView rg = s.label("من صفحة " + (base + 1) + " إلى صفحة " + to, 16, 0xFF3E8E74);
                rg.setTypeface(null, android.graphics.Typeface.BOLD);
                card.addView(rg);
                card.addView(s.label((dt ? "أنجزت كل صفحات اليوم" : "أنت الآن في صفحة " + (done + 1) + " • بقي " + (to - done) + " صفحة من ورد اليوم"), 13, 0xFF8A948F));
                String st = diff == 0 ? "على المسار تماماً" : diff > 0 ? "متقدّم بـ " + diff + " صفحة عن الخطة" : "متأخر بـ " + (-diff) + " صفحة عن الخطة";
                if (elapsed >= days) st = "انتهت المدة، تبقّى " + remaining + " صفحة";
                card.addView(s.label(st, 13, diff >= 0 && elapsed < days ? 0xFF3E8E74 : 0xFFC0392B));
            }
            card.addView(s.label("آخر يوم في الخطة: " + end, 12, 0xFF8A948F));
            android.widget.LinearLayout.LayoutParams cp = new android.widget.LinearLayout.LayoutParams(-1, -2);
            cp.topMargin = s.dp(8);
            s.box.addView(card, cp);

            s.section("الإجراءات");
            if (!dt && !fin) s.row("أنهيت ورد اليوم (إلى صفحة " + to + ")", "✓", () -> {
                prefs.edit().putInt("done", Math.max(done, to)).apply();
                s.d.dismiss();
                plan();
            });
            if (done > base) s.row("تراجع عن تقدّم اليوم", "↻", () -> {
                prefs.edit().putInt("done", base).apply();
                s.d.dismiss();
                plan();
            });
            s.row("تعديل الصفحات المنجزة", done + " صفحة", () -> {
                android.widget.EditText in = new android.widget.EditText(this);
                in.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
                in.setText(String.valueOf(done));
                in.setSelectAllOnFocus(true);
                in.setHint("من 0 إلى " + total);
                new AlertDialog.Builder(this).setTitle("كم صفحة أنجزت حتى الآن؟").setView(in)
                    .setPositiveButton("حفظ", (d, x) -> {
                        int n;
                        try { n = Integer.parseInt(in.getText().toString().trim()); } catch (NumberFormatException e) { toast("أدخل رقماً صحيحاً"); return; }
                        n = Math.max(0, Math.min(total, n));
                        prefs.edit().putInt("done", n).putInt("base", n).putInt("bday", today()).apply();
                        s.d.dismiss();
                        plan();
                    }).setNegativeButton("إلغاء", null).show();
            });
            sw(s, "تتبع التقدم تلقائياً من صفحة الموقع", "wirdauto");
            s.row("إلغاء الخطة", "✕", () -> new AlertDialog.Builder(this).setTitle("إلغاء الخطة الحالية؟")
                .setMessage("سيُحذف تقدّمك في هذه الخطة.")
                .setPositiveButton("إلغاء الخطة", (d, x) -> {
                    prefs.edit().remove("days").remove("start").remove("done").remove("base").remove("bday").apply();
                    s.d.dismiss();
                    plan();
                }).setNegativeButton("رجوع", null).show());
        } else {
            s.box.addView(s.label("اختر مدة الختم لتظهر لك الصفحات اليومية والتقدم والمتبقي (" + total + " صفحة).", 14, 0xFF8A948F));
        }
        s.section(days > 0 ? "خطة جديدة (تستبدل الحالية)" : "ابدأ خطة");
        for (int n : new int[]{30, 60, 90, 180, 365})
            s.row("ختم في " + n + " يوماً", "≈ " + ((total + n - 1) / n) + " صفحة يومياً", () -> confirmPlan(s, n));
        s.row("عدد أيام مخصص", "اكتب الرقم", () -> {
            android.widget.EditText in = new android.widget.EditText(this);
            in.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            in.setHint("عدد الأيام (1 - 3650)");
            new AlertDialog.Builder(this).setTitle("في كم يوماً تريد الختم؟").setView(in)
                .setPositiveButton("التالي", (d, x) -> {
                    int n;
                    try { n = Integer.parseInt(in.getText().toString().trim()); } catch (NumberFormatException e) { toast("أدخل رقماً صحيحاً"); return; }
                    if (n < 1 || n > 3650) { toast("اختر من 1 إلى 3650 يوماً"); return; }
                    confirmPlan(s, n);
                }).setNegativeButton("إلغاء", null).show();
        });
        s.show();
    }

    // ---------- بحث الإعدادات ----------

    void searchSheet() {
        final Sheet s = new Sheet(this, "بحث في الإعدادات", on("night"));
        final android.widget.EditText q = new android.widget.EditText(this);
        q.setHint("اكتب مثلاً: تغليظ، خط، صوت، تحديث");
        q.setSingleLine(true);
        q.setTextColor(Sheet.text(on("night")));
        q.setHintTextColor(0xFF8A948F);
        s.box.addView(q);
        s.markKeep();
        final Runnable fill = () -> {
            String t = q.getText().toString();
            s.refilter(t);
            if (Sheet.norm(t).isEmpty()) {
                s.box.addView(s.label("اكتب كلمة للبحث في كل الإعدادات", 14, 0xFF8A948F));
                return;
            }
            for (int c = 0; c < CATS.length; c++) buildCategory(c, s);
            s.cat = "عام";
            s.section("عام");
            s.row("أكمل من حيث توقفت", "‹", () -> { s.d.dismiss(); books(); });
            s.row("خطة الختم", "‹", () -> { s.d.dismiss(); plan(); });
            s.row("تحديث التطبيق", AppUpdater.installedName(this), () -> updateSheet());
            buildUpdate(s);
            if (s.empty()) s.box.addView(s.label("لا توجد نتائج", 14, 0xFF8A948F));
        };
        reopen = fill;
        q.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) { fill.run(); }
            public void afterTextChanged(android.text.Editable e) {}
        });
        fill.run();
        s.d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
            | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        s.show();
        q.requestFocus();
    }

    // ---------- أوضاع القراءة وإعادة الضبط ----------

    static final String[] PRESETS = {"ليلي", "خط كبير", "ورقي مريح", "ليلي بخط كبير"};

    // كل ما يخص الشكل فقط؛ العلامات والخطة والتنزيلات والنسخ الاحتياطي لا تُمسّ
    static final String[] LOOK_KEYS = {"theme", "night", "vsz", "vbw", "tsz", "tbw", "tlh", "tfont", "tjust", "mg", "zoom", "usz",
        "under", "vmode", "pin", "pinh", "digits", "ayah", "rsz", "r3", "asz2", "ash", "bar", "hide", "follow", "fit", "noplayer", "repbtn"};

    void preset(int k) {
        SharedPreferences.Editor e = prefs.edit();
        if (k == 0 || k == 3) e.putInt("theme", 5).putBoolean("night", true);
        if (k == 2) e.putInt("theme", 1).putBoolean("night", false);
        if (k == 1 || k == 3) e.putInt("vsz", 150).putInt("tsz", 150).putInt("tlh", 130).putInt("usz", 115);
        if (k == 2) e.putInt("vsz", 110).putInt("tsz", 110).putInt("tlh", 130);
        e.apply();
        apply();
        toast("طُبّق وضع «" + PRESETS[k] + "»");
        if (reopen != null) reopen.run();
    }

    void resetLook() {
        new AlertDialog.Builder(this).setTitle("إعادة الإعدادات للوضع الافتراضي؟")
            .setMessage("يعيد الألوان والخطوط والأحجام والأشرطة إلى أصلها. لا يحذف العلامات ولا التنزيلات ولا خطة الختم ولا النسخ الاحتياطي.")
            .setPositiveButton("إعادة", (d, w) -> {
                SharedPreferences.Editor e = prefs.edit();
                for (String key : LOOK_KEYS) e.remove(key);
                e.apply();
                apply();
                web.reload();
                toast("أُعيدت الإعدادات");
                if (reopen != null) reopen.run();
            }).setNegativeButton("إلغاء", null).show();
    }

    // ---------- تكرار مقطع صوتي للحفظ ----------

    static final int[] REP_COUNTS = {2, 3, 5, 10, 20, 0};

    int repN() { return Math.max(0, prefs.getInt("repn", 3)); }

    String repName(int n) { return n == 0 ? "بلا حد" : n + " مرات"; }

    // يثبّت حالة التكرار ومؤقته في الصفحة مرة واحدة: بداية ونهاية بثواني الصوت، وعدّاد
    static final String REP = "window._rp=window._rp||{a:0,b:0,n:3,c:0,on:false,st:0};"
        + "if(!window._rpH){window._rpH=1;setInterval(function(){var r=window._rp,m=window._m;if(!r.on||!m)return;var t=m.currentTime;"
        + "if(t>=r.b-0.08&&t<r.b+1.5){r.c++;if(r.n>0&&r.c>=r.n){r.on=false;r.st=0;m.pause();return}m.currentTime=r.a;if(m.paused)m.play()}"
        + "else if(t>=r.b+1.5||t<r.a-1){r.on=false;r.st=0}},80)}";

    void repRun(String body) {
        web.evaluateJavascript("(function(){var m=window._m;" + REP + "var r=window._rp;if(!m)return -1;" + body + "})()", v -> {
            int c;
            try { c = Integer.parseInt(v.trim()); } catch (Exception e) { return; }
            switch (c) {
                case -1: toast("شغّل الصوت أولاً"); break;
                case 0: toast("أُوقف التكرار"); break;
                case 1: toast("حُددت البداية. اضغط عند نهاية المقطع"); break;
                case 2: toast("بدأ التكرار: " + repName(repN())); break;
                case 3: toast("اجعل النهاية بعد البداية بأكثر من نصف ثانية"); break;
                case 4: toast("حدّد البداية أولاً"); break;
            }
        });
    }

    static final String SET_END = "r.b=m.currentTime;r.n=%d;r.c=0;r.on=true;r.st=2;m.currentTime=r.a;if(m.paused)m.play();return 2";

    void repMark(boolean start) {
        if (start) repRun("r.on=false;r.a=m.currentTime;r.st=1;return 1");
        else repRun("if(r.st!==1)return 4;if(m.currentTime<=r.a+0.5)return 3;" + String.format(java.util.Locale.US, SET_END, repN()));
    }

    // زر الشريط: ضغطة للبداية، ثانية للنهاية وبدء التكرار، ثالثة للإيقاف
    void repTap() {
        repRun("if(r.on){r.on=false;r.st=0;return 0}if(r.st!==1){r.a=m.currentTime;r.st=1;return 1}"
            + "if(m.currentTime<=r.a+0.5)return 3;" + String.format(java.util.Locale.US, SET_END, repN()));
    }

    void toast(String t) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show(); }
}
