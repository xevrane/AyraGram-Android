package com.ayragram;

import org.telegram.messenger.R;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Texts that belong to AyraGram. Telegram's online language packs must not replace them. */
public final class AyraStrings {

    private static final Set<String> KEYS = new HashSet<>(Arrays.asList(
            "AppName", "AppNameBeta", "Page1Title", "Page2Title", "Page3Title", "Page4Title",
            "Page5Title", "Page6Title", "Page1Message", "Page2Message", "Page3Message", "Page4Message",
            "Page5Message", "Page6Message", "AppIconVintage", "AppIconAqua", "AppIconPremium", "AppIconTurbo",
            "AppIconNox"));

    private static final Set<Integer> IDS = new HashSet<>(Arrays.asList(
            R.string.AppName, R.string.AppNameBeta, R.string.Page1Title, R.string.Page2Title,
            R.string.Page3Title, R.string.Page4Title, R.string.Page5Title, R.string.Page6Title,
            R.string.Page1Message, R.string.Page2Message, R.string.Page3Message, R.string.Page4Message,
            R.string.Page5Message, R.string.Page6Message, R.string.AppIconVintage, R.string.AppIconAqua,
            R.string.AppIconPremium, R.string.AppIconTurbo, R.string.AppIconNox));

    /** Texts where the app speaks about itself. Only the name changes, in any language. */
    private static final Set<String> NAMED_KEYS = new HashSet<>(Arrays.asList(
            "ContactsPermissionAlert", "NotificationsPermissionAlertSubtitle", "QRCodePermissionNoCameraWithHint",
            "AppUpdate", "AppUpdateBeta", "LiveLocationPausedText",
            "UpdateTelegram", "UpdateAppAlert", "AllowReadCall",
            "AllowReadCallAndLog", "AllowReadCallLog", "AllowFillNumber",
            "PermissionStorageWithHint", "PermissionNoAudioWithHint", "PermissionNoBluetoothWithHint",
            "PermissionNoAudioVideoWithHint", "PermissionNoCameraWithHint", "PermissionNoCameraMicVideo",
            "PermissionNoLocation", "PermissionNoLocationStory", "PermissionNoLocationFriends",
            "PermissionNoLocationNavigation", "PermissionNoContactsSharing", "PermissionNoContactsSaving",
            "PermissionNoStorageAvatar", "PermissionNoAudioStorageStory", "PermissionDrawAboveOtherApps",
            "PermissionDrawAboveOtherAppsGroupCall", "PermissionXiaomiLockscreen", "PermissionFSILockscreen",
            "PermissionBackgroundLocation", "VoipNeedMicPermissionWithHint", "VoipNeedMicCameraPermissionWithHint",
            "VoipNeedCameraPermission", "AllowBackgroundActivityInfo", "AllowBackgroundActivityInfoOneUIBelowS",
            "AllowBackgroundActivityInfoOneUIAboveS", "BotLocationPermissionRequestDeniedApp", "AgeVerificationNeedCameraPermission",
            "UnsupportedBlockMessage", "UnsupportedMessageMessage"));

    private static final Set<Integer> NAMED_IDS = new HashSet<>(Arrays.asList(
            R.string.ContactsPermissionAlert, R.string.NotificationsPermissionAlertSubtitle,
            R.string.QRCodePermissionNoCameraWithHint, R.string.AppUpdate,
            R.string.AppUpdateBeta, R.string.LiveLocationPausedText,
            R.string.UpdateTelegram, R.string.UpdateAppAlert,
            R.string.AllowReadCall, R.string.AllowReadCallAndLog,
            R.string.AllowReadCallLog, R.string.AllowFillNumber,
            R.string.PermissionStorageWithHint, R.string.PermissionNoAudioWithHint,
            R.string.PermissionNoBluetoothWithHint, R.string.PermissionNoAudioVideoWithHint,
            R.string.PermissionNoCameraWithHint, R.string.PermissionNoCameraMicVideo,
            R.string.PermissionNoLocation, R.string.PermissionNoLocationStory,
            R.string.PermissionNoLocationFriends, R.string.PermissionNoLocationNavigation,
            R.string.PermissionNoContactsSharing, R.string.PermissionNoContactsSaving,
            R.string.PermissionNoStorageAvatar, R.string.PermissionNoAudioStorageStory,
            R.string.PermissionDrawAboveOtherApps, R.string.PermissionDrawAboveOtherAppsGroupCall,
            R.string.PermissionXiaomiLockscreen, R.string.PermissionFSILockscreen,
            R.string.PermissionBackgroundLocation, R.string.VoipNeedMicPermissionWithHint,
            R.string.VoipNeedMicCameraPermissionWithHint, R.string.VoipNeedCameraPermission,
            R.string.AllowBackgroundActivityInfo, R.string.AllowBackgroundActivityInfoOneUIBelowS,
            R.string.AllowBackgroundActivityInfoOneUIAboveS, R.string.BotLocationPermissionRequestDeniedApp,
            R.string.AgeVerificationNeedCameraPermission, R.string.UnsupportedBlockMessage,
            R.string.UnsupportedMessageMessage));

    private AyraStrings() {
    }

    public static boolean isOwn(String key, int stringRes) {
        return key != null && KEYS.contains(key) || IDS.contains(stringRes);
    }

    public static String rename(String key, int stringRes, String value) {
        if (value == null || !(key != null && NAMED_KEYS.contains(key) || NAMED_IDS.contains(stringRes))) {
            return value;
        }
        return value.replace("Telegram", "AyraGram");
    }
}
