package com.example.tafsir;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.json.*;

class Offline {
    static final int[] COUNT = {7,286,200,176,120,165,206,75,129,109,123,111,43,52,99,128,111,110,98,135,112,78,118,64,77,227,93,88,69,60,34,30,73,54,45,83,182,88,75,85,54,53,89,59,37,35,38,29,18,45,60,49,62,55,78,96,29,22,24,13,14,11,11,18,12,12,30,52,52,44,28,28,20,56,40,31,50,40,46,42,29,19,36,25,22,17,19,26,30,20,15,21,11,8,8,19,5,8,8,11,11,8,3,9,5,4,7,3,6,3,5,4,5,6};

    // يجمع نص الصفحة المعروضة: [1, آية] أو [0, شرح]
    static final String GRAB = "(function(){var R=document.querySelector('main')||document.body,B=[],key=null,seen={},sura=0;"
        + "var num=function(t){return +t.replace(/[\u0660-\u0669]/g,function(d){return d.charCodeAt(0)-1632})};"
        + "document.querySelectorAll('button.play-ayah[data-sa]').forEach(function(k){var a=k.getAttribute('data-sa').split(',');if(!sura)sura=+a[0];if(+a[0]===sura)seen[+a[1]]=1});"
        + "var w=document.createTreeWalker(R,NodeFilter.SHOW_TEXT,null),n;while((n=w.nextNode())){var p=n.parentElement;"
        + "if(!p||p.closest('button,script,style,nav,header,audio,textarea,.ayah-tag,[data-ub],#_vp,#_va,#player-cont')||(window._p&&window._p.contains(p))||!n.nodeValue.trim())continue;"
        + "var h=p.closest('.result-hding'),g=h||p;while(!h&&g!==R&&/^(inline|contents)/.test(getComputedStyle(g).display))g=g.parentElement;"
        + "if(g!==key){key=g;B.push([h?1:0,''])}B[B.length-1][1]+=n.nodeValue}"
        + "B.forEach(function(b){if(b[0]){var re=/\u06DD\\s*([0-9\u0660-\u0669]+)/g,m;while((m=re.exec(b[1])))seen[num(m[1])]=1}});"
        + "var au=window._m||document.querySelector('audio');"
        + "return{sura:sura,seen:Object.keys(seen).map(Number),blocks:B,audio:au?au.currentSrc:'',title:document.title,url:location.href}})()";

    static File root(Context c) { return new File(c.getExternalFilesDir(null), "offline"); }

    static void toast(Context c, String s) { Toast.makeText(c, s, Toast.LENGTH_LONG).show(); }

    static void write(File f, String s) throws IOException { Files.write(f.toPath(), s.getBytes(StandardCharsets.UTF_8)); }

    static JSONObject read(File dir) throws Exception {
        return new JSONObject(new String(Files.readAllBytes(new File(dir, "data.json").toPath()), StandardCharsets.UTF_8));
    }

    static void save(Activity a, WebView web) {
        web.evaluateJavascript(GRAB, r -> {
            try {
                JSONObject o = new JSONObject(r);
                int sura = o.getInt("sura");
                if (sura < 1 || sura > 114) { toast(a, "افتح صفحة سورة أولاً"); return; }
                boolean[] has = new boolean[COUNT[sura - 1] + 1];
                JSONArray seen = o.getJSONArray("seen");
                for (int i = 0; i < seen.length(); i++) if (seen.getInt(i) < has.length) has[seen.getInt(i)] = true;
                int missing = 0;
                for (int i = 1; i < has.length; i++) if (!has[i]) missing++;
                if (missing > 0) { toast(a, "السورة لم تُحمَّل كاملة (ينقص " + missing + " آية). انزل إلى آخرها ثم أعد المحاولة"); return; }
                String src = o.optString("audio");
                if (!src.startsWith("https://")) { toast(a, "شغّل الصوت لحظة ثم أوقفه، وأعد المحاولة"); return; }
                File dir = new File(root(a), String.valueOf(o.getString("url").hashCode()));
                delete(a, dir);
                if (!dir.mkdirs()) throw new IOException();
                DownloadManager.Request q = new DownloadManager.Request(Uri.parse(src))
                    .setTitle("صوت السورة " + sura)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalFilesDir(a, null, "offline/" + dir.getName() + "/audio.mp3");
                String cookie = CookieManager.getInstance().getCookie(src);
                if (cookie != null) q.addRequestHeader("Cookie", cookie);
                q.addRequestHeader("Referer", o.getString("url"));
                o.put("dm", a.getSystemService(DownloadManager.class).enqueue(q));
                write(new File(dir, "data.json"), o.toString());
                toast(a, "حُفظ النص، وبدأ تنزيل الصوت. تابعه في الإشعارات");
            } catch (Exception e) { toast(a, "تعذر الحفظ"); }
        });
    }

    static boolean audioReady(Context c, long id) {
        try (Cursor q = c.getSystemService(DownloadManager.class).query(new DownloadManager.Query().setFilterById(id))) {
            return q.moveToFirst() && q.getInt(q.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL;
        }
    }

    static void delete(Context c, File dir) {
        try { c.getSystemService(DownloadManager.class).remove(read(dir).getLong("dm")); } catch (Exception e) { }
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) f.delete();
        dir.delete();
    }

    static long size(File dir) {
        long n = 0;
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) n += f.isDirectory() ? size(f) : f.length();
        return n;
    }

    static String mb(long n) { return String.format(java.util.Locale.US, "%.1f م.ب", n / 1048576.0); }

    static void list(Activity a, boolean dark) {
        Sheet s = new Sheet(a, "السور المحفوظة", dark);
        s.section("اضغط للفتح");
        File[] dirs = root(a).listFiles();
        if (dirs != null) for (File dir : dirs) {
            try {
                JSONObject o = read(dir);
                String name = "سورة " + o.getInt("sura") + " — " + o.optString("title");
                boolean ready = audioReady(a, o.getLong("dm"));
                s.row(name, ready ? mb(size(dir)) : "الصوت غير مكتمل", () -> {
                    s.d.dismiss();
                    a.startActivity(new Intent(a, OfflineActivity.class).putExtra("dir", dir.getName()));
                });
                s.row("حذف: سورة " + o.getInt("sura"), "✕", () -> new AlertDialog.Builder(a).setTitle("حذف السورة المحفوظة؟")
                    .setPositiveButton("حذف", (d, w) -> { delete(a, dir); s.d.dismiss(); })
                    .setNegativeButton("إلغاء", null).show());
            } catch (Exception e) { }
        }
        s.show();
    }
}
