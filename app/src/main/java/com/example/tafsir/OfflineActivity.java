package com.example.tafsir;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.WindowManager;
import android.webkit.WebView;
import java.io.File;
import org.json.*;

public class OfflineActivity extends Activity {
    WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        setContentView(web);
        if (getSharedPreferences("app", MODE_PRIVATE).getBoolean("keepOn", false))
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (MainActivity.current != null) MainActivity.current.js("if(window._m)window._m.pause()");
        PlayService.offline = web;
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(true);
        web.setWebChromeClient(new android.webkit.WebChromeClient());
        SharedPreferences p = getSharedPreferences("app", MODE_PRIVATE);
        try {
            File dir = new File(Offline.root(this), getIntent().getStringExtra("dir"));
            JSONObject o = Offline.read(dir);
            boolean night = p.getBoolean("night", false);
            StringBuilder h = new StringBuilder("<!doctype html><html dir=rtl><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'><style>body{margin:0;padding:64px ")
                .append(Math.max(12, p.getInt("mg", 14))).append("px 130px;line-height:1.9;background:").append(night ? "#121514;color:#e8ecea" : "#fffdf8;color:#1b1f1d")
                .append("}.v{font-size:").append(p.getInt("vsz", 100) * 22 / 100).append("px;text-align:center}.t{font-size:")
                .append(p.getInt("tsz", 100) * 18 / 100).append("px}audio{width:100%}.bar{position:fixed;left:0;right:0;display:flex;gap:6px;padding:8px;background:#255b49}")
                .append("#top{top:0}#bot{bottom:0;flex-wrap:wrap;justify-content:center}input{min-width:0;flex:1;font-size:16px;padding:6px}")
                .append("button{font-size:15px;padding:6px 12px}mark{background:#f4d35e;color:#000}</style><body>")
                .append("<div class=bar id=top><input id=n type=number placeholder='رقم الآية'><button onclick=go()>انتقل</button>")
                .append("<input id=q placeholder='ابحث في السورة'><button onclick=find()>بحث</button></div>");
            if (!Offline.audioReady(this, o.getLong("dm"))) h.append("<p class=t>الصوت لم يكتمل تنزيله بعد.</p>");
            JSONArray b = o.getJSONArray("blocks");
            for (int i = 0; i < b.length(); i++)
                h.append("<div class=").append(b.getJSONArray(i).getInt(0) == 1 ? "v" : "t").append('>')
                    .append(TextUtils.htmlEncode(b.getJSONArray(i).getString(1))).append("</div>");
            h.append("<div class=bar id=bot><audio id=a controls src=audio.mp3></audio><button onclick=skip(-15)>-15 ث</button>")
                .append("<button onclick=toggle()>تشغيل / إيقاف</button><button onclick=skip(15)>+15 ث</button><button id=r onclick=speed()></button></div><script>")
                .append("var a=document.getElementById('a'),s=localStorage,k=location.pathname,R=[75,100,125,150,200],r=+(s.rate||").append(p.getInt("rate", 100)).append("),last=-1,lastq='';")
                .append("function rate(){a.playbackRate=r/100;document.getElementById('r').textContent=r/100+'×'}")
                .append("function speed(){r=R[(R.indexOf(r)+1)%R.length];s.rate=r;rate()}")
                .append("function skip(x){a.currentTime=Math.max(0,a.currentTime+x)}")
                .append("function toggle(){a.paused?a.play():a.pause()}")
                .append("function num(t){return +t.replace(/[\\u0660-\\u0669]/g,function(d){return d.charCodeAt(0)-1632})}")
                .append("function go(){var n=+document.getElementById('n').value,V=document.querySelectorAll('.v');for(var i=0;i<V.length;i++){var m,e=/\\u06DD\\s*([0-9\\u0660-\\u0669]+)/g;while((m=e.exec(V[i].textContent)))if(num(m[1])===n){V[i].scrollIntoView();scrollBy(0,-70);return}}alert('لم أجد الآية')}")
                .append("function norm(t){return t.replace(/[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]/g,'').replace(/[\\u0622\\u0623\\u0625\\u0671]/g,'\\u0627')}")
                .append("function find(){var q=norm(document.getElementById('q').value.trim()),D=document.querySelectorAll('.v,.t');if(!q)return;if(q!==lastq){last=-1;lastq=q}")
                .append("D.forEach(function(d){d.style.outline=''});for(var j=1;j<=D.length;j++){var i=(last+j)%D.length;if(norm(D[i].textContent).indexOf(q)>=0){last=i;D[i].style.outline='3px solid #d98e04';D[i].scrollIntoView();scrollBy(0,-70);return}}alert('لا نتائج')}")
                .append("a.onloadedmetadata=function(){a.currentTime=+s['t'+k]||0;rate()};")
                .append("a.ontimeupdate=function(){if(a.currentTime>3)s['t'+k]=a.currentTime};")
                .append("onscroll=function(){s['y'+k]=scrollY};scrollTo(0,+s['y'+k]||0);rate()")
                .append("</script>");
            File page = new File(dir, "index.html");
            Offline.write(page, h.toString());
            web.loadUrl(Uri.fromFile(page).toString());
        } catch (Exception e) {
            Offline.toast(this, "تعذر فتح السورة");
            finish();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        stopService(new Intent(this, PlayService.class));
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (getSharedPreferences("app", MODE_PRIVATE).getBoolean("background", false) && !isFinishing()) {
            Intent i = new Intent(this, PlayService.class);
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        } else web.evaluateJavascript("a.pause()", null);
    }

    @Override
    protected void onDestroy() {
        PlayService.offline = null;
        stopService(new Intent(this, PlayService.class));
        web.destroy();
        super.onDestroy();
    }
}
