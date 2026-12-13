package com.example.tafsir;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

/**
 * فحص يومي للتحديث في الخلفية: يقرأ update.json فقط (بضعة بايتات) ولا ينزّل APK.
 * إن وُجد إصدار أحدث يُظهر إشعاراً مرة واحدة لكل إصدار؛ الضغط عليه يفتح نافذة التحديث.
 * يُوقَف من الإعدادات > تحديث التطبيق > «فحص التحديث تلقائياً كل يوم».
 */
public class UpdateCheck extends JobService {
    static final String A_CHECK = "com.example.tafsir.CHECK_UPDATE";
    private static final int JOB = 77;
    private static final int NOTE = 4244;
    private static final String CH = "tafsir_update_avail";

    static String url(Context c, SharedPreferences p) {
        return p.getString("updurl", AppUpdater.defaultUrl(c));
    }

    /** يجدول الفحص اليومي أو يلغيه بحسب الإعداد. آمن للاستدعاء مراراً. */
    static void schedule(Context c) {
        try {
            SharedPreferences p = c.getSharedPreferences("app", 0);
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            if (!p.getBoolean("autoupd", true) || AppUpdater.metaUrl(url(c, p)) == null) {
                js.cancel(JOB);
                return;
            }
            if (js.getPendingJob(JOB) != null) return;
            js.schedule(new JobInfo.Builder(JOB, new ComponentName(c, UpdateCheck.class))
                .setPeriodic(24L * 60 * 60 * 1000)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .build());
        } catch (Exception ignored) { }
    }

    @Override
    public boolean onStartJob(final JobParameters params) {
        final SharedPreferences p = getSharedPreferences("app", 0);
        String u = url(this, p);
        if (!p.getBoolean("autoupd", true) || AppUpdater.metaUrl(u) == null) return false;
        AppUpdater.check(this, u, (r, error) -> {
            try {
                if (r != null && error == null && r.newer) {
                    String key = r.code + "|" + r.name;
                    if (!key.equals(p.getString("upd_notified", ""))) {
                        notifyNew(r);
                        p.edit().putString("upd_notified", key).apply();
                    }
                }
            } catch (Exception ignored) { }
            jobFinished(params, false);
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) { return false; }

    private void notifyNew(AppUpdater.Release r) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(CH, "توفر تحديث", NotificationManager.IMPORTANCE_DEFAULT));
            b = new Notification.Builder(this, CH);
        } else b = new Notification.Builder(this);
        PendingIntent open = PendingIntent.getActivity(this, 7,
            new Intent(this, MainActivity.class).setAction(A_CHECK).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        nm.notify(NOTE, b.setSmallIcon(R.drawable.icon).setContentTitle("يتوفر تحديث للتطبيق")
            .setContentText(r.name.isEmpty() ? "اضغط لعرض التحديث" : "الإصدار " + r.name + " • اضغط لعرض التحديث")
            .setAutoCancel(true).setContentIntent(open).build());
    }
}
