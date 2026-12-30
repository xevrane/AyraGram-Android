package com.ayragram;

import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Translation with Yandex, for people who choose it. */
public final class AyraTranslate {

    private static final int MAX = 9000;
    private static final String ID = UUID.randomUUID().toString().replace("-", "");

    private AyraTranslate() {
    }

    public static boolean yandex() {
        return AyraConfig.yandexTranslate.get();
    }

    /** Answers on the main thread with the text, or null and whether there were too many requests. */
    public static void run(String text, String to, Utilities.Callback2<String, Boolean> done) {
        final String language = to == null ? "en" : to.split("[_-]")[0];
        new Thread(() -> {
            String result = null;
            boolean limit = false;
            try {
                final StringBuilder all = new StringBuilder();
                for (int from = 0; from < text.length(); ) {
                    int till = Math.min(text.length(), from + MAX);
                    if (till < text.length()) {
                        final int line = text.lastIndexOf('\n', till);
                        if (line > from) till = line + 1;
                    }
                    final HttpURLConnection c = (HttpURLConnection) new URL("https://translate.yandex.net/api/v1/tr.json/translate?srv=android&id=" + ID + "-0-0").openConnection();
                    try {
                        c.setConnectTimeout(15000);
                        c.setReadTimeout(15000);
                        c.setDoOutput(true);
                        c.setRequestProperty("User-Agent", "AyraGram");
                        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                        try (OutputStream o = c.getOutputStream()) {
                            o.write(("lang=" + Uri.encode(language) + "&text=" + Uri.encode(text.substring(from, till))).getBytes(StandardCharsets.UTF_8));
                        }
                        limit = c.getResponseCode() == 429;
                        final ByteArrayOutputStream b = new ByteArrayOutputStream();
                        try (InputStream i = c.getInputStream()) {
                            final byte[] part = new byte[8192];
                            for (int n; (n = i.read(part)) > 0; ) b.write(part, 0, n);
                        }
                        final JSONArray lines = new JSONObject(b.toString("UTF-8")).getJSONArray("text");
                        for (int i = 0; i < lines.length(); i++) all.append(lines.getString(i));
                    } finally {
                        c.disconnect();
                    }
                    from = till;
                }
                result = all.toString();
            } catch (Exception e) {
                FileLog.e(e);
            }
            final String answer = result;
            final boolean tooMany = limit;
            AndroidUtilities.runOnUIThread(() -> done.run(answer, tooMany));
        }).start();
    }
}
