package com.example.tafsir;

import android.app.*;
import android.content.*;
import android.os.Build;
import java.util.Calendar;

public class Reminder extends BroadcastReceiver {
    static void schedule(Context c) {
        SharedPreferences p = c.getSharedPreferences("app", 0);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(c, 2, new Intent(c, Reminder.class), PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        if (!p.getBoolean("remind", false)) return;
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, p.getInt("hour", 20));
        t.set(Calendar.MINUTE, p.getInt("minute", 0));
        t.set(Calendar.SECOND, 0);
        if (t.getTimeInMillis() <= System.currentTimeMillis()) t.add(Calendar.DATE, 1);
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pi);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel("wird", "الورد اليومي", NotificationManager.IMPORTANCE_DEFAULT));
            b = new Notification.Builder(c, "wird");
        } else b = new Notification.Builder(c);
        nm.notify(2, b.setSmallIcon(R.drawable.icon).setContentTitle("وردك اليومي من التفسير")
            .setAutoCancel(true).setContentIntent(PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).build());
    }
}
