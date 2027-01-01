package com.ayragram;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.ui.LaunchActivity;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;

/** Periodic background check. Never downloads or installs a package. */
public final class AyraUpdateJob extends JobService {
    private static final int ID = 0x41797261;
    private static final String CHANNEL = "ayra_releases";
    private JobParameters active;
    private volatile HttpURLConnection connection;

    public static void schedule(Context context) {
        if (context == null || Build.VERSION.SDK_INT < 21) return;
        try {
            JobScheduler jobs = (JobScheduler) context.getSystemService(JOB_SCHEDULER_SERVICE);
            if (!AyraConfig.autoUpdate.get()) {
                jobs.cancel(ID);
                NotificationManagerCompat.from(context).cancel(ID);
                return;
            }
            for (JobInfo job : jobs.getAllPendingJobs()) if (job.getId() == ID) return;
            jobs.schedule(new JobInfo.Builder(ID, new ComponentName(context, AyraUpdateJob.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true).setPeriodic(3600000L).build());
        } catch (RuntimeException e) { FileLog.e(e); }
    }

    @Override public boolean onStartJob(JobParameters params) {
        if (!AyraConfig.autoUpdate.get() || !NotificationManagerCompat.from(this).areNotificationsEnabled()) return false;
        active = params;
        new Thread(() -> {
            String candidate = null;
            HttpURLConnection http = null;
            try {
                http = (HttpURLConnection) new URL(BuildConfig.AYRA_UPDATE_URL).openConnection();
                connection = http;
                http.setConnectTimeout(12000);
                http.setReadTimeout(15000);
                http.setRequestProperty("User-Agent", "AyraGram");
                if (http.getResponseCode() == 200) {
                    StringBuilder json = new StringBuilder();
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(http.getInputStream(), "UTF-8"))) {
                        char[] buffer = new char[4096];
                        int n;
                        while ((n = reader.read(buffer)) >= 0) {
                            if (json.length() + n > 1048576) throw new java.io.IOException("Release response too large");
                            json.append(buffer, 0, n);
                        }
                    }
                    JSONObject data = new JSONObject(json.toString());
                    if (!data.optBoolean("draft") && !data.optBoolean("prerelease")) {
                        JSONArray assets = data.getJSONArray("assets");
                        outer: for (String abi : Build.SUPPORTED_ABIS) {
                            for (int i=0; i<assets.length(); i++) {
                                String name = assets.getJSONObject(i).optString("name");
                                Matcher match = AyraUpdater.NAME.matcher(name);
                                if (match.matches() && AyraUpdater.shortName(abi).equals(match.group(3))) {
                                    candidate = name;
                                    break outer;
                                }
                            }
                        }
                    }
                }
            } catch (Exception e) { FileLog.e(e); }
            finally {
                if (http != null) http.disconnect();
                if (connection == http) connection = null;
            }
            String result = candidate;
            new Handler(Looper.getMainLooper()).post(() -> {
                if (active != params) return;
                active = null;
                try {
                    if (result != null && AyraConfig.autoUpdate.get() && !AyraConfig.quietNow()) announce(result);
                } catch (RuntimeException e) { FileLog.e(e); }
                finally { jobFinished(params, false); }
            });
        }, "Ayra release check").start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) {
        active = null;
        HttpURLConnection c = connection;
        if (c != null) c.disconnect();
        return false;
    }

    private void announce(String name) {
        Matcher m = AyraUpdater.NAME.matcher(name);
        if (!m.matches()) return;
        int build = Integer.parseInt(m.group(2));
        SharedPreferences p = getSharedPreferences("ayra_update", MODE_PRIVATE);
        if (!AyraRules.shouldNotify(build, AyraUpdater.installed(), p.getInt("announced", 0), p.getInt("shownCode", 0))) return;
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(new NotificationChannel(CHANNEL, "App updates", NotificationManager.IMPORTANCE_DEFAULT));
            if (manager.getNotificationChannel(CHANNEL).getImportance() == NotificationManager.IMPORTANCE_NONE) return;
        }
        Intent open = new Intent(Intent.ACTION_VIEW, Uri.parse("tg://settings/ayragram/0"), this, LaunchActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent tap = PendingIntent.getActivity(this, ID, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        manager.notify(ID, new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.notification).setAutoCancel(true).setContentIntent(tap)
                .setContentTitle("AyraGram " + m.group(1) + " is available")
                .setContentText("Build " + build + " • Tap to review the update").build());
        p.edit().putInt("announced", build).apply();
    }
}
