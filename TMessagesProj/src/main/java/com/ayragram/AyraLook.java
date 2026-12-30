package com.ayragram;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/** Small choices about the look. */
public final class AyraLook {

    static final String[] CODE_FONTS = {"Phone", "Roboto Mono", "Typewriter"};
    private static final android.graphics.Typeface typewriter = android.graphics.Typeface.create("serif-monospace", android.graphics.Typeface.NORMAL);

    private AyraLook() {
    }

    /** The font of code in messages. */
    public static android.graphics.Typeface mono() {
        final int font = AyraConfig.codeFont.get();
        final android.graphics.Typeface t = font == 1 ? AndroidUtilities.getTypeface(AndroidUtilities.TYPEFACE_ROBOTO_MONO) : font == 2 ? typewriter : null;
        return t != null ? t : android.graphics.Typeface.MONOSPACE;
    }

    public static void useCodeFont() {
        for (android.text.TextPaint p : new android.text.TextPaint[]{Theme.chat_msgTextCodePaint, Theme.chat_msgTextCode2Paint, Theme.chat_msgTextCode3Paint}) {
            if (p != null) p.setTypeface(mono());
        }
    }

    public static boolean hidesReactions(org.telegram.messenger.MessageObject m) {
        if (m.getDialogId() > 0) return AyraConfig.hidePrivateReactions.get();
        return m.messageOwner != null && m.messageOwner.post ? AyraConfig.hideChannelReactions.get() : AyraConfig.hideGroupReactions.get();
    }

    /** The corner radius of a photo of this size. */
    public static int radius(int size) {
        return size * Math.max(0, Math.min(100, AyraConfig.avatarCorners.get())) / 200;
    }

    /** Scales a radius that was meant to make a circle. */
    public static int round(int radius) {
        final int percent = AyraConfig.avatarCorners.get();
        return percent >= 100 ? radius : radius * Math.max(0, percent) / 100;
    }
}
