package com.example.tafsir;

import android.content.Context;
import android.net.ConnectivityManager;
import android.webkit.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;

// نسخة من ملفات الصفحة الأصلية لتعمل دون إنترنت
class Mirror {
    static String key(String url) {
        int i = url.indexOf('#');
        if (i >= 0) url = url.substring(0, i);
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest(url.getBytes(StandardCharsets.UTF_8));
            return String.format("%040x", new java.math.BigInteger(1, d));
        } catch (Exception e) { return String.valueOf(url.hashCode()); }
    }

    static boolean has(File dir, String pageUrl) { return new File(dir, "web/" + key(pageUrl)).exists(); }

    static void save(Context c, File dir, JSONObject o) {
        Context app = c.getApplicationContext();
        android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
        String ua = WebSettings.getDefaultUserAgent(app);
        new Thread(() -> {
            int failed = 0;
            boolean page = false;
            try {
                File web = new File(dir, "web");
                web.mkdirs();
                String main = o.getString("url"), audio = o.getString("audio");
                LinkedHashSet<String> urls = new LinkedHashSet<>();
                urls.add(main);
                JSONArray a = o.getJSONArray("res");
                for (int i = 0; i < a.length(); i++) urls.add(a.getString(i));
                for (String u : urls) {
                    if (!u.startsWith("https://") || u.equals(audio)) continue;
                    try {
                        fetch(web, u, main, ua);
                        if (u.equals(main)) page = true;
                    } catch (Exception e) { failed++; }
                }
            } catch (Exception e) { failed++; }
            String msg = !page ? "تعذر حفظ الصفحة الأصلية، أعد المحاولة"
                : failed == 0 ? "حُفظت الصفحة كاملة" : "حُفظت الصفحة، وتعذر حفظ " + failed + " من ملفاتها";
            ui.post(() -> Offline.toast(app, msg));
        }).start();
    }

    static void fetch(File web, String url, String referer, String ua) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(20000);
        h.setReadTimeout(20000);
        h.setRequestProperty("Referer", referer);
        h.setRequestProperty("User-Agent", ua);
        String cookie = android.webkit.CookieManager.getInstance().getCookie(url);
        if (cookie != null) h.setRequestProperty("Cookie", cookie);
        try {
            if (h.getResponseCode() != 200) throw new IOException();
            File tmp = new File(web, key(url) + ".tmp");
            try (InputStream in = h.getInputStream()) {
                Files.copy(in, tmp.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            String type = h.getContentType();
            Offline.write(new File(web, key(url) + ".type"), type == null ? "application/octet-stream" : type);
            if (!tmp.renameTo(new File(web, key(url)))) throw new IOException();
        } finally { h.disconnect(); }
    }

    static WebResourceResponse serve(Context c, WebResourceRequest r) {
        if (!"GET".equals(r.getMethod()) || !"https".equals(r.getUrl().getScheme())) return null;
        File[] dirs = Offline.root(c).listFiles();
        if (dirs == null) return null;
        String url = r.getUrl().toString();
        try {
            // الصوت المحفوظ يُستعمل دائماً، وWebView يتولى التقديم والتأخير (Range)
            for (File dir : dirs) {
                File mp3 = new File(dir, "audio.mp3");
                if (mp3.exists() && url.equals(Offline.read(dir).optString("audio")))
                    return response("audio/mpeg", null, mp3);
            }
            ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
            if (cm.getActiveNetworkInfo() != null) return null;
            String k = key(url);
            for (File dir : dirs) {
                File f = new File(dir, "web/" + k);
                if (!f.exists()) continue;
                String type = new String(Files.readAllBytes(new File(dir, "web/" + k + ".type").toPath()), StandardCharsets.UTF_8);
                String[] p = type.split(";");
                int i = type.toLowerCase(Locale.US).indexOf("charset=");
                return response(p[0].trim(), i < 0 ? "UTF-8" : type.substring(i + 8).split(";")[0].trim(), f);
            }
        } catch (Exception e) { }
        return null;
    }

    static WebResourceResponse response(String mime, String charset, File f) throws IOException {
        Map<String, String> h = new HashMap<>();
        h.put("Access-Control-Allow-Origin", "*");
        h.put("Content-Length", String.valueOf(f.length()));
        h.put("Accept-Ranges", "bytes");
        return new WebResourceResponse(mime, charset, 200, "OK", h, new FileInputStream(f));
    }
}
