package com.ayragram;

/** Small choices about the look. */
public final class AyraLook {

    private AyraLook() {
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
