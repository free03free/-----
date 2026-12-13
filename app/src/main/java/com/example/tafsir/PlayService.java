package com.example.tafsir;

import android.app.*;
import android.content.Intent;
import android.os.*;

public class PlayService extends Service {
    PowerManager.WakeLock lock;
    static android.webkit.WebView offline;

    Notification.Action action(String name, String act, int code) {
        PendingIntent p = PendingIntent.getService(this, code,
            new Intent(this, PlayService.class).setAction(act), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Action.Builder(null, name, p).build();
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        String act = i == null ? null : i.getAction();
        if (act != null) {
            int sec = act.equals("back") ? -15 : act.equals("fwd") ? 15 : 0;
            if (offline != null) offline.evaluateJavascript(sec == 0 ? "toggle()" : "skip(" + sec + ")", null);
            else if (MainActivity.current != null) MainActivity.current.js("var m=window._m;if(m){"
                + (sec == 0 ? "m.paused?m.play():m.pause()" : "m.currentTime+=" + sec) + "}");
        }
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("play", "التشغيل", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "play");
        } else b = new Notification.Builder(this);
        PendingIntent open = PendingIntent.getActivity(this, offline == null ? 0 : 5,
            new Intent(this, offline == null ? MainActivity.class : OfflineActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT), PendingIntent.FLAG_IMMUTABLE);
        startForeground(1, b.setSmallIcon(R.drawable.icon).setContentTitle("تفسير القرآن الكريم")
            .setContentText("التشغيل في الخلفية").setContentIntent(open)
            .addAction(action("-15 ث", "back", 2))
            .addAction(action("تشغيل / إيقاف", "toggle", 1))
            .addAction(action("+15 ث", "fwd", 3)).build());
        if (lock == null) {
            lock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tafsir:play");
            lock.acquire(8 * 60 * 60 * 1000L);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() { if (lock != null && lock.isHeld()) lock.release(); }
}
