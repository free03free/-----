package com.example.tafsir;

import android.app.*;
import android.content.*;
import android.net.ConnectivityManager;
import android.os.*;
import java.io.*;
import java.net.*;
import java.util.concurrent.ConcurrentHashMap;
import org.json.JSONObject;

public class DownService extends Service {
    static final ConcurrentHashMap<String, Job> jobs = new ConcurrentHashMap<>();
    final Handler handler = new Handler(Looper.getMainLooper());
    PowerManager.WakeLock lock;

    static SharedPreferences state(Context c) { return c.getSharedPreferences("dl", 0); }

    static class Job extends Thread {
        final Context c;
        final File dir;
        volatile boolean stop;
        volatile String note = "جارٍ الاتصال";
        volatile HttpURLConnection conn;

        Job(Context c, File dir) { this.c = c; this.dir = dir; }

        // بعد هذا الاستدعاء لا يُكتب أي شيء في الملف
        synchronized void halt() {
            stop = true;
            interrupt();
            HttpURLConnection h = conn;
            if (h != null) new Thread(h::disconnect).start();
        }

        @Override public void run() {
            String k = dir.getName();
            File part = new File(dir, "audio.part");
            SharedPreferences s = state(c);
            int wait = 3;
            while (!stop) {
                long before = part.length();
                try {
                    boolean wifi = c.getSharedPreferences("app", 0).getBoolean("wifi", false);
                    if (wifi && c.getSystemService(ConnectivityManager.class).isActiveNetworkMetered()) {
                        note = "ينتظر الواي فاي";
                        Thread.sleep(5000);
                        continue;
                    }
                    JSONObject o = Offline.read(dir);
                    String tag = s.getString("tag_" + k, null);
                    // دون بصمة للملف لا يمكن ضمان سلامة المتابعة إلا بمطابقة الحجم
                    long have = part.length(), total = s.getLong("total_" + k, -1);
                    HttpURLConnection h = (HttpURLConnection) new URL(o.getString("audio")).openConnection();
                    conn = h;
                    h.setConnectTimeout(30000);
                    h.setReadTimeout(30000);
                    h.setRequestProperty("Accept-Encoding", "identity");
                    h.setRequestProperty("Referer", o.getString("url"));
                    h.setRequestProperty("User-Agent", android.webkit.WebSettings.getDefaultUserAgent(c));
                    String cookie = android.webkit.CookieManager.getInstance().getCookie(o.getString("audio"));
                    if (cookie != null) h.setRequestProperty("Cookie", cookie);
                    if (have > 0) {
                        h.setRequestProperty("Range", "bytes=" + have + "-");
                        if (tag != null) h.setRequestProperty("If-Range", tag);
                    }
                    int code = h.getResponseCode();
                    if (code == 416 && have == total) { finish(part, k); return; }
                    if (code == 416) { part.delete(); continue; }
                    if (code != 200 && code != 206) {
                        if (code >= 400 && code < 500 && code != 408 && code != 429) { fail(k, "رفض الخادم الطلب (" + code + ")"); return; }
                        throw new IOException();
                    }
                    boolean resume = code == 206;
                    long len = h.getContentLengthLong(), all = len < 0 ? -1 : len + (resume ? have : 0);
                    if (resume) {
                        String range = h.getHeaderField("Content-Range");
                        if (range == null || !range.startsWith("bytes " + have + "-") || (total > 0 && all > 0 && all != total)) {
                            part.delete();
                            continue;
                        }
                    }
                    String etag = h.getHeaderField("ETag");
                    if (etag == null || etag.startsWith("W/")) etag = h.getHeaderField("Last-Modified");
                    s.edit().putLong("total_" + k, all).putString("tag_" + k, etag).apply();
                    note = null;
                    try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(part, resume)) {
                        byte[] b = new byte[16384];
                        int n;
                        while ((n = in.read(b)) > 0) {
                            synchronized (this) {
                                if (stop) return;
                                out.write(b, 0, n);
                            }
                        }
                    }
                    if (all > 0 && part.length() != all) throw new IOException();
                    finish(part, k);
                    return;
                } catch (InterruptedException e) {
                    return;
                } catch (Exception e) {
                    if (stop) return;
                    if (dir.getUsableSpace() < 1048576) { fail(k, "لا توجد مساحة كافية"); return; }
                    if (part.length() > before) wait = 3;
                    note = "ينتظر الشبكة";
                    try { Thread.sleep(wait * 1000L); } catch (InterruptedException x) { return; }
                    wait = Math.min(30, wait * 2);
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        }

        synchronized void finish(File part, String k) {
            if (!stop && !part.renameTo(new File(dir, "audio.mp3"))) fail(k, "تعذر حفظ الملف");
            else {
                jobs.remove(k, this);
                if (!stop) done();
            }
        }

        void done() {
            Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "down") : new Notification.Builder(c);
            c.getSystemService(NotificationManager.class).notify(dir.getName().hashCode(), b.setSmallIcon(R.drawable.icon)
                .setContentTitle("اكتمل تنزيل صوت السورة").setAutoCancel(true).build());
        }

        void fail(String k, String why) {
            state(c).edit().putString("err_" + k, why).apply();
            jobs.remove(k, this);
        }
    }

    static void begin(Context c, File dir) {
        String k = dir.getName();
        if (new File(dir, "audio.mp3").exists() || jobs.containsKey(k)) return;
        state(c).edit().remove("err_" + k).apply();
        Job j = new Job(c.getApplicationContext(), dir);
        jobs.put(k, j);
        j.start();
        Intent i = new Intent(c, DownService.class);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    static void pause(File dir) {
        Job j = jobs.remove(dir.getName());
        if (j != null) j.halt();
    }

    static void reset(Context c, File dir) {
        pause(dir);
        new File(dir, "audio.part").delete();
        new File(dir, "audio.mp3").delete();
        String k = dir.getName();
        state(c).edit().remove("total_" + k).remove("tag_" + k).remove("err_" + k).apply();
    }

    static String status(Context c, File dir) {
        String k = dir.getName();
        if (new File(dir, "audio.mp3").exists()) return "مكتمل";
        long got = new File(dir, "audio.part").length(), all = state(c).getLong("total_" + k, -1);
        String p = got == 0 ? "" : all > 0 ? " " + (got * 100 / all) + "% (" + Offline.mb(got) + " من " + Offline.mb(all) + ")" : " " + Offline.mb(got);
        Job j = jobs.get(k);
        if (j != null) return (j.note == null ? "جارٍ التنزيل" : j.note) + p;
        String err = state(c).getString("err_" + k, null);
        if (err != null) return "فشل: " + err + p;
        return got > 0 ? "متوقف مؤقتاً" + p : "الصوت غير موجود";
    }

    final Runnable tick = new Runnable() {
        @Override public void run() {
            if (jobs.isEmpty()) { stopSelf(); return; }
            getSystemService(NotificationManager.class).notify(2, note());
            handler.postDelayed(this, 1000);
        }
    };

    Notification note() {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("down", "التنزيل", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "down");
        } else b = new Notification.Builder(this);
        String text = "";
        for (Job j : jobs.values()) text = status(this, j.dir);
        PendingIntent stop = PendingIntent.getService(this, 7,
            new Intent(this, DownService.class).setAction("pause"), PendingIntent.FLAG_IMMUTABLE);
        return b.setSmallIcon(R.drawable.icon).setContentTitle("تنزيل الصوت (" + jobs.size() + ")")
            .setContentText(text).setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(null, "إيقاف الكل مؤقتاً", stop).build()).build();
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        startForeground(2, note());
        if (i != null && "pause".equals(i.getAction()))
            for (Job j : jobs.values()) pause(j.dir);
        if (lock == null) {
            lock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tafsir:down");
            lock.acquire(8 * 60 * 60 * 1000L);
        }
        handler.removeCallbacks(tick);
        handler.post(tick);
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(tick);
        if (lock != null && lock.isHeld()) lock.release();
    }
}
