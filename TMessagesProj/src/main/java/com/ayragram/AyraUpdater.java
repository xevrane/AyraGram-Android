package com.ayragram;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.AsyncTask;
import android.os.Build;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BetaUpdate;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.web.HttpGetFileTask;
import org.telegram.ui.web.HttpGetTask;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Updates from the GitHub releases page. A release needs a file named AyraGram-version-build-processor.apk,
 * for example AyraGram-13.4.6-7422-arm64.apk. The build is APP_VERSION_CODE in gradle.properties and must go up.
 * Android itself refuses an update that is signed with another key.
 * Everything here runs on the main thread, except the check of the downloaded file.
 */
public final class AyraUpdater {

    /** GitHub answers 60 questions an hour for each internet address, which people may share. */
    private static final long CHECK_EVERY = 10 * 60_000L, REMIND_EVERY = 24 * 3600_000L;
    static final Pattern NAME = Pattern.compile("AyraGram-(\\d+(?:\\.\\d+)*)-(\\d{1,9})-(\\w+)\\.apk");

    private static boolean loaded, checking, downloading, waitsForPermission;
    private static float progress;
    private static HttpGetFileTask task;

    private static String version, notes, url, sha256, path;
    private static int code;
    private static long size;

    private AyraUpdater() {
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("ayra_update", Context.MODE_PRIVATE);
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        final SharedPreferences p = prefs();
        code = p.getInt("code", 0);
        version = p.getString("version", null);
        notes = p.getString("notes", null);
        url = p.getString("url", null);
        sha256 = p.getString("sha256", null);
        size = p.getLong("size", 0);
        path = p.getString("path", null);
        if (code != 0 && code <= installed()) forget();
    }

    /** The build adds one more digit to APP_VERSION_CODE. */
    static int installed() {
        return SharedConfig.buildVersion() / 10;
    }

    private static void save() {
        prefs().edit().putInt("code", code).putString("version", version).putString("notes", notes).putString("url", url)
            .putString("sha256", sha256).putLong("size", size).putString("path", path).apply();
    }

    /** The update is installed, or the release was replaced by another one. */
    private static void forget() {
        if (path != null) new File(path).delete();
        code = 0;
        size = 0;
        version = notes = url = sha256 = path = null;
        save();
    }

    // ---- What the update bar and the update window ask for

    public static BetaUpdate get() {
        load();
        return code == 0 ? null : new BetaUpdate(version, code, notes);
    }

    public static long size() {
        load();
        return size;
    }

    public static boolean isDownloading() {
        return downloading;
    }

    public static float progress() {
        return progress;
    }

    public static File file() {
        load();
        if (path == null) return null;
        final File f = new File(path);
        if (f.exists()) return f;
        path = null;
        save();
        return null;
    }

    public static void install(Activity activity) {
        final File f = file();
        if (f == null || activity == null) return;
        waitsForPermission = !mayInstall();
        AndroidUtilities.openForView(f, "AyraGram.apk", "application/vnd.android.package-archive", activity, null, false);
    }

    private static boolean mayInstall() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ApplicationLoader.applicationContext.getPackageManager().canRequestPackageInstalls();
    }

    // ---- Check

    private static final Runnable again = () -> {
        final Activity open = org.telegram.ui.LaunchActivity.instance;
        if (open != null && !ApplicationLoader.mainInterfacePaused) check(open, false, null);
    };

    /** force: the user asked for it, so they always get an answer. */
    public static void check(Activity activity, boolean force, Browser.Progress wait) {
        load();
        AyraUpdateJob.schedule(activity);
        // look again while the app stays open
        AndroidUtilities.cancelRunOnUIThread(again);
        AndroidUtilities.runOnUIThread(again, CHECK_EVERY + 1000);
        if (!force && waitsForPermission && mayInstall()) { // back from Android's settings
            install(activity);
            return;
        }
        if (!force && !AyraConfig.autoUpdate.get()) return;
        final long now = System.currentTimeMillis();
        if (!force && Math.abs(now - prefs().getLong("checked", 0)) < CHECK_EVERY) {
            show(activity, false);
            return;
        }
        if (checking) {
            if (wait != null) wait.end();
            return;
        }
        checking = true;
        prefs().edit().putLong("checked", now).apply(); // also when it fails, so that a refusal is not asked again at once
        new HttpGetTask(answer -> {
            checking = false;
            if (wait != null) wait.end();
            final boolean ok = read(answer);
            if (code != 0) {
                show(activity, force);
            } else if (force) {
                say(ok ? LocaleController.getString(R.string.YourVersionIsLatest) : "Can't check for updates now. Try again later");
            }
        }).setHeader("User-Agent", "AyraGram").setHeader("Accept", "application/vnd.github+json")
            .executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR, BuildConfig.AYRA_UPDATE_URL);
    }

    private static boolean read(String answer) {
        if (answer == null) return false;
        try {
            final JSONObject release = new JSONObject(answer);
            final JSONArray assets = release.getJSONArray("assets");
            for (String abi : Build.SUPPORTED_ABIS) {
                for (int i = 0; i < assets.length(); i++) {
                    final JSONObject a = assets.getJSONObject(i);
                    final Matcher m = NAME.matcher(a.getString("name"));
                    if (!m.matches() || !shortName(abi).equals(m.group(3))) continue;
                    found(Integer.parseInt(m.group(2)), m.group(1), release.isNull("body") ? null : release.optString("body"), a);
                    return true;
                }
            }
            return true; // a release without a file for this phone
        } catch (Exception e) {
            FileLog.e(e);
            return false;
        }
    }

    private static void found(int newCode, String newVersion, String text, JSONObject asset) throws Exception {
        final String newUrl = asset.getString("browser_download_url"), digest = asset.isNull("digest") ? "" : asset.optString("digest");
        final String newSha = digest.startsWith("sha256:") ? digest.substring(7) : null;
        final int before = code;
        if (newCode != code || !TextUtils.equals(newSha, sha256)) {
            cancel();
            forget();
        }
        if (newCode > installed()) {
            code = newCode;
            version = newVersion;
            notes = text == null ? null : text.replace("\r", "").replaceAll("(?m)^#+ *", "").replaceAll("(?m)^[*-] +", "• ").trim();
            url = newUrl;
            sha256 = newSha;
            size = asset.optLong("size");
            save();
        }
        if (code != before) changed(NotificationCenter.appUpdateAvailable);
    }

    static String shortName(String abi) {
        return "arm64-v8a".equals(abi) ? "arm64" : "armeabi-v7a".equals(abi) ? "arm32" : abi;
    }

    /** By itself the window comes at most once a day. The bar below the chat list stays. */
    private static void show(Activity activity, boolean force) {
        if (code == 0 || downloading || activity == null || activity.isFinishing() || SharedConfig.appLocked) return;
        final long now = System.currentTimeMillis();
        if (!force && prefs().getInt("shownCode", 0) == code && Math.abs(now - prefs().getLong("shown", 0)) < REMIND_EVERY) return;
        prefs().edit().putInt("shownCode", code).putLong("shown", now).apply();
        ApplicationLoader.applicationLoaderInstance.showCustomUpdateAppPopup(activity, get(), UserConfig.selectedAccount);
    }

    // ---- Download

    public static void download() {
        load();
        if (downloading || code == 0 || file() != null) return;
        downloading = true;
        progress = 0;
        // Android may read this folder for the installation, and clearing the cache leaves it alone
        final File dir = new File(ApplicationLoader.applicationContext.getFilesDir(), "cache"), to = new File(dir, "update-" + System.currentTimeMillis() + ".apk");
        dir.mkdirs();
        final File[] old = dir.listFiles((d, name) -> name.startsWith("update-"));
        if (old != null) for (File f : old) f.delete();
        final int wantedCode = code;
        final String wantedSha = sha256;
        final HttpGetFileTask[] me = new HttpGetFileTask[1];
        me[0] = task = new HttpGetFileTask(f -> Utilities.globalQueue.postRunnable(() -> {
            final boolean good = f != null && isGood(f, wantedCode, wantedSha);
            if (!good) (f != null ? f : to).delete();
            AndroidUtilities.runOnUIThread(() -> {
                if (task != me[0]) { // cancelled while the file was being checked
                    if (good) f.delete();
                    return;
                }
                task = null;
                downloading = false;
                if (good) {
                    path = f.getAbsolutePath();
                    save();
                } else {
                    say("The update didn't download correctly. Try again");
                }
                changed(NotificationCenter.appUpdateAvailable);
                if (good) install(LaunchActivity.instance);
            });
        }), p -> {
            if (task != me[0]) return;
            if ((int) (p * 100) == (int) (progress * 100)) return;
            progress = p;
            changed(NotificationCenter.appUpdateLoading);
        }).setDestFile(to);
        task.executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR, url);
        changed(NotificationCenter.appUpdateLoading);
    }

    public static void cancel() {
        if (!downloading) return;
        downloading = false;
        if (task != null) task.cancel(false);
        task = null;
        changed(NotificationCenter.appUpdateAvailable);
    }

    private static boolean isGood(File f, int wantedCode, String wantedSha) {
        try {
            if (wantedSha != null) {
                final MessageDigest d = MessageDigest.getInstance("SHA-256");
                try (InputStream in = new FileInputStream(f)) {
                    final byte[] b = new byte[65536];
                    for (int n; (n = in.read(b)) > 0; ) d.update(b, 0, n);
                }
                if (!wantedSha.equalsIgnoreCase(Utilities.bytesToHex(d.digest()))) return false;
            }
            final Context c = ApplicationLoader.applicationContext;
            final PackageInfo info = c.getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(), 0);
            return info != null && c.getPackageName().equals(info.packageName) && info.versionCode / 10 == wantedCode;
        } catch (Exception e) {
            FileLog.e(e);
            return false;
        }
    }

    private static void changed(int what) {
        NotificationCenter.getGlobalInstance().postNotificationName(what);
    }

    private static void say(String text) {
        final BaseFragment f = LaunchActivity.getLastFragment();
        if (f != null) BulletinFactory.of(f).createSimpleBulletin(R.raw.chats_infotip, text).show();
    }
}
