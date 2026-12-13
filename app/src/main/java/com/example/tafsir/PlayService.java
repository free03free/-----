package com.example.tafsir;

import android.app.*;
import android.content.Intent;
import android.os.*;

public class PlayService extends Service {
    PowerManager.WakeLock lock;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && "toggle".equals(i.getAction()) && MainActivity.current != null)
            MainActivity.current.js("var m=window._m;if(m){m.paused?m.play():m.pause()}");
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("play", "التشغيل", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "play");
        } else b = new Notification.Builder(this);
        PendingIntent open = PendingIntent.getActivity(this, 0,
            new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent toggle = PendingIntent.getService(this, 1,
            new Intent(this, PlayService.class).setAction("toggle"), PendingIntent.FLAG_IMMUTABLE);
        startForeground(1, b.setSmallIcon(R.drawable.icon).setContentTitle("تفسير القرآن الكريم")
            .setContentText("التشغيل في الخلفية").setContentIntent(open)
            .addAction(new Notification.Action.Builder(null, "تشغيل / إيقاف", toggle).build()).build());
        if (lock == null) {
            lock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tafsir:play");
            lock.acquire(3 * 60 * 60 * 1000L);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() { if (lock != null && lock.isHeld()) lock.release(); }
}
