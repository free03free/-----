package com.example.tafsir;

import android.app.*;
import android.content.*;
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
        + "return{sura:sura,seen:Object.keys(seen).map(Number),blocks:B,audio:au?au.currentSrc:'',title:document.title,url:location.href,"
        + "res:performance.getEntriesByType('resource').map(function(e){return e.name}).concat(Array.prototype.map.call(document.querySelectorAll('script[src],link[rel=stylesheet],img[src]'),function(e){return e.src||e.href}))}})()";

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
                Runnable go = () -> {
                    try {
                        delete(a, dir);
                        if (!dir.mkdirs()) throw new IOException();
                        o.put("date", System.currentTimeMillis());
                        download(a, o, dir);
                        Mirror.save(a, dir, o);
                        toast(a, "حُفظ النص، وبدأ تنزيل الصوت. تابعه في «إدارة التنزيلات»");
                    } catch (Exception e) { toast(a, "تعذر الحفظ"); }
                };
                if (new File(dir, "data.json").exists())
                    new AlertDialog.Builder(a).setTitle("السورة محفوظة. إعادة تنزيلها؟")
                        .setPositiveButton("إعادة", (d, w) -> go.run()).setNegativeButton("إلغاء", null).show();
                else go.run();
            } catch (Exception e) { toast(a, "تعذر الحفظ"); }
        });
    }

    static void download(Context c, JSONObject o, File dir) throws Exception {
        DownService.reset(c, dir);
        write(new File(dir, "data.json"), o.toString());
        DownService.begin(c, dir);
    }

    static final String[] NAMES = "الفاتحة البقرة آل_عمران النساء المائدة الأنعام الأعراف الأنفال التوبة يونس هود يوسف الرعد إبراهيم الحجر النحل الإسراء الكهف مريم طه الأنبياء الحج المؤمنون النور الفرقان الشعراء النمل القصص العنكبوت الروم لقمان السجدة الأحزاب سبأ فاطر يس الصافات ص الزمر غافر فصلت الشورى الزخرف الدخان الجاثية الأحقاف محمد الفتح الحجرات ق الذاريات الطور النجم القمر الرحمن الواقعة الحديد المجادلة الحشر الممتحنة الصف الجمعة المنافقون التغابن الطلاق التحريم الملك القلم الحاقة المعارج نوح الجن المزمل المدثر القيامة الإنسان المرسلات النبأ النازعات عبس التكوير الانفطار المطففين الانشقاق البروج الطارق الأعلى الغاشية الفجر البلد الشمس الليل الضحى الشرح التين العلق القدر البينة الزلزلة العاديات القارعة التكاثر العصر الهمزة الفيل قريش الماعون الكوثر الكافرون النصر المسد الإخلاص الفلق الناس".split(" ");

    static String name(int sura) { return NAMES[sura - 1].replace('_', ' '); }

    static boolean audioReady(File dir) { return new File(dir, "audio.mp3").exists(); }

    static void delete(Context c, File dir) {
        DownService.reset(c, dir);
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) {
            if (f.isDirectory()) { File[] in = f.listFiles(); if (in != null) for (File g : in) g.delete(); }
            f.delete();
        }
        dir.delete();
    }

    static long size(File dir) {
        long n = 0;
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) n += f.isDirectory() ? size(f) : f.length();
        return n;
    }

    static String mb(long n) { return String.format(java.util.Locale.US, "%.1f م.ب", n / 1048576.0); }

    static String duration(File f) {
        android.media.MediaMetadataRetriever m = new android.media.MediaMetadataRetriever();
        try {
            m.setDataSource(f.getPath());
            long t = Long.parseLong(m.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)) / 1000;
            return String.format(java.util.Locale.US, "%d:%02d:%02d", t / 3600, t / 60 % 60, t % 60);
        } catch (Exception e) { return "—"; }
        finally { try { m.release(); } catch (Exception e) { } }
    }

    // يحدّث النص كل ثانية ما دامت النافذة مفتوحة
    static void live(Sheet s, android.widget.TextView v, java.util.function.Supplier<String> text) {
        v.post(new Runnable() {
            @Override public void run() {
                v.setText(text.get());
                if (s.d.isShowing()) v.postDelayed(this, 1000);
            }
        });
    }

    static void list(Activity a, boolean dark) {
        Sheet s = new Sheet(a, "إدارة التنزيلات", dark);
        File[] dirs = root(a).listFiles();
        if (dirs == null) dirs = new File[0];
        File[] all = dirs;
        s.section("ملخص");
        s.row("السور المحفوظة", String.valueOf(all.length), () -> {});
        s.row("المساحة المستعملة", mb(size(root(a))), () -> {});
        s.row("المساحة الفارغة في الهاتف", mb(a.getExternalFilesDir(null).getUsableSpace()), () -> {});
        SharedPreferences p = a.getSharedPreferences("app", 0);
        s.toggle("التنزيل الجديد عبر الواي فاي فقط", p.getBoolean("wifi", false), c -> p.edit().putBoolean("wifi", c).apply());
        s.section("السور (اضغط للتفاصيل والتحكم)");
        for (File dir : all) {
            try {
                JSONObject o = read(dir);
                android.widget.TextView v = s.row("سورة " + name(o.getInt("sura")), "", () -> { s.d.dismiss(); details(a, dark, dir); });
                v.setMaxWidth(s.dp(190));
                live(s, v, () -> DownService.status(a, dir));
            } catch (Exception e) { }
        }
        if (all.length > 0) {
            s.section("عام");
            s.row("إيقاف الكل مؤقتاً", "⏸", () -> { for (File dir : all) DownService.pause(dir); });
            s.row("متابعة كل غير المكتمل", "▶", () -> { for (File dir : all) DownService.begin(a, dir); });
            s.row("حذف كل التنزيلات", "✕", () -> confirm(a, "حذف كل السور المحفوظة؟", () -> {
                for (File dir : all) delete(a, dir);
                s.d.dismiss();
                list(a, dark);
            }));
        }
        s.show();
    }

    static void confirm(Activity a, String q, Runnable yes) {
        new AlertDialog.Builder(a).setTitle(q).setPositiveButton("نعم", (d, w) -> yes.run()).setNegativeButton("لا", null).show();
    }

    static void details(Activity a, boolean dark, File dir) {
        try {
            JSONObject o = read(dir);
            int sura = o.getInt("sura");
            long audio = new File(dir, audioReady(dir) ? "audio.mp3" : "audio.part").length(), text = new File(dir, "data.json").length();
            Sheet s = new Sheet(a, "سورة " + name(sura), dark);
            s.section("المعلومات");
            s.row("الصفحة", o.optString("title"), () -> {}).setMaxWidth(s.dp(200));
            s.row("رقم السورة / عدد الآيات", sura + " / " + COUNT[sura - 1], () -> {});
            s.row("تاريخ الحفظ", o.has("date") ? java.text.DateFormat.getDateTimeInstance(2, 3).format(new java.util.Date(o.getLong("date"))) : "—", () -> {});
            s.row("حجم النص", mb(text), () -> {});
            s.row("حجم الصوت", mb(audio), () -> {});
            s.row("مدة الصوت", audioReady(dir) ? duration(new File(dir, "audio.mp3")) : "—", () -> {});
            android.widget.TextView v = s.row("حالة الصوت", "", () -> {});
            v.setMaxWidth(s.dp(210));
            live(s, v, () -> DownService.status(a, dir));
            s.section("التحكم");
            s.row("إيقاف مؤقت", "⏸", () -> DownService.pause(dir));
            s.row("متابعة التنزيل", "▶", () -> DownService.begin(a, dir));
            s.row("فتح السورة", "‹", () -> {
                s.d.dismiss();
                String url = o.optString("url");
                if (Mirror.has(dir, url) && MainActivity.current != null) MainActivity.current.web.loadUrl(url);
                else a.startActivity(new Intent(a, OfflineActivity.class).putExtra("dir", dir.getName()));
            });
            s.row("إعادة تنزيل الصوت من البداية", "↻", () -> confirm(a, "إعادة تنزيل الصوت من البداية؟", () -> {
                try { download(a, o, dir); } catch (Exception e) { toast(a, "تعذر التنزيل"); }
                s.d.dismiss();
                details(a, dark, dir);
            }));
            s.row("إلغاء التنزيل / حذف الصوت فقط", "✕", () -> confirm(a, "حذف الصوت وإبقاء النص؟", () -> {
                DownService.reset(a, dir);
                s.d.dismiss();
                details(a, dark, dir);
            }));
            s.row("حذف السورة كاملة", "✕", () -> confirm(a, "حذف السورة المحفوظة؟", () -> { delete(a, dir); s.d.dismiss(); list(a, dark); }));
            s.row("رجوع إلى القائمة", "›", () -> { s.d.dismiss(); list(a, dark); });
            s.show();
        } catch (Exception e) { toast(a, "تعذر قراءة بيانات السورة"); }
    }
}
