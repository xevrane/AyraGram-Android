package com.ayragram;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.view.View;

import androidx.core.content.FileProvider;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.RecyclerListView;

import java.io.File;
import java.io.FileOutputStream;

/** Makes a picture of messages, as they look on the screen. */
final class AyraShot {

    private AyraShot() {
    }

    static void ask(ChatActivity f, MessageObject message) {
        new AyraMenu.Choice()
            .add(R.drawable.msg_photos, "Only this message", () -> later(f, message))
            .add(R.drawable.msg_photos, "Everything on the screen", () -> later(f, null))
            .show(f, "Message Shot");
    }

    // the menu has to be gone and the row has to be drawn in its normal state
    private static void later(ChatActivity f, MessageObject message) {
        AndroidUtilities.runOnUIThread(() -> make(f, message), 350);
    }

    private static void make(ChatActivity f, MessageObject message) {
        final RecyclerListView list = f.getChatListView();
        if (list == null || f.getParentActivity() == null) return;
        int top = list.getHeight(), bottom = 0;
        for (int i = 0; i < list.getChildCount(); i++) {
            final View child = list.getChildAt(i);
            if (message != null) {
                if (!(child instanceof ChatMessageCell)) continue;
                final MessageObject m = ((ChatMessageCell) child).getMessageObject();
                if (m == null || m.getId() != message.getId() && (message.getGroupId() == 0 || m.getGroupId() != message.getGroupId())) continue;
            }
            top = Math.min(top, child.getTop());
            bottom = Math.max(bottom, child.getBottom());
        }
        top = Math.max(top, message == null ? list.getPaddingTop() : 0);
        bottom = Math.min(bottom, message == null ? list.getHeight() - list.getPaddingBottom() : list.getHeight());
        if (bottom - top <= 0) {
            AyraMenu.toast(f, "Scroll to the message first");
            return;
        }
        final int pad = dp(12), from = top;
        final Bitmap picture;
        try {
            picture = Bitmap.createBitmap(list.getWidth(), bottom - top + pad * 2, Bitmap.Config.ARGB_8888);
            final Canvas canvas = new Canvas(picture);
            canvas.drawColor(Theme.getColor(Theme.key_windowBackgroundWhite));
            final Drawable wall = Theme.getCachedWallpaperNonBlocking();
            if (wall != null) {
                final android.graphics.Rect old = wall.copyBounds();
                wall.setBounds(0, 0, picture.getWidth(), Math.max(picture.getHeight(), list.getHeight()));
                wall.draw(canvas);
                wall.setBounds(old);
            }
            canvas.clipRect(0, pad, picture.getWidth(), picture.getHeight() - pad);
            canvas.translate(0, pad - from);
            list.draw(canvas);
        } catch (Throwable e) {
            FileLog.e(e);
            AyraMenu.toast(f, "Couldn't make the picture");
            return;
        }
        Utilities.globalQueue.postRunnable(() -> {
            final File file = new File(AndroidUtilities.getSharingDirectory(), "ayragram_" + System.currentTimeMillis() + ".png");
            file.getParentFile().mkdirs();
            try (FileOutputStream out = new FileOutputStream(file)) {
                picture.compress(Bitmap.CompressFormat.PNG, 100, out);
            } catch (Exception e) {
                FileLog.e(e);
                return;
            }
            AndroidUtilities.runOnUIThread(() -> {
                if (f.getParentActivity() == null) return;
                final Uri uri = FileProvider.getUriForFile(f.getParentActivity(), ApplicationLoader.getApplicationId() + ".provider", file);
                final Intent send = new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                send.setClipData(android.content.ClipData.newRawUri(null, uri));
                f.getParentActivity().startActivity(Intent.createChooser(send, "Message Shot"));
            });
        });
    }
}
