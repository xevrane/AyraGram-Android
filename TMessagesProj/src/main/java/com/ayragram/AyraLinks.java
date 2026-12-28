package com.ayragram;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Sends some links through sites that show better previews. */
public final class AyraLinks {

    private static final Pattern LINK = Pattern.compile("(https?://)(?:www\\.|mobile\\.|m\\.)?(twitter\\.com|x\\.com|tiktok\\.com|reddit\\.com|instagram\\.com)(/[^\\s]+)", Pattern.CASE_INSENSITIVE);

    private AyraLinks() {
    }

    public static String improve(String text) {
        if (text == null || !text.contains("://")) return text;
        final Matcher m = LINK.matcher(text);
        final StringBuffer out = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(out, Matcher.quoteReplacement(m.group(1) + site(m.group(2).toLowerCase()) + m.group(3)));
        }
        return m.appendTail(out).toString();
    }

    private static String site(String host) {
        switch (host) {
            case "twitter.com": return "fxtwitter.com";
            case "x.com": return "fixupx.com";
            case "tiktok.com": return "vxtiktok.com";
            case "reddit.com": return "rxddit.com";
            default: return "kkinstagram.com";
        }
    }
}
