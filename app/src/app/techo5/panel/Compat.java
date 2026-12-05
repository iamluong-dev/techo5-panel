package app.techo5.panel;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Process;
import android.os.UserManager;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * What Android 7.1 (API 25, Fire OS 6 on the Echo Show 5) lacks of what the app uses: foreground
 * service starts, notification channels and java.nio.file arrived with Android 8.0. Everything else
 * calls these instead, and on Android 8.0 and later they do what the app always did.
 *
 * <p>On this branch the floor is Android 5.0 (API 21): getSystemService(Class) and the runtime
 * permission calls arrived with Android 6.0, so service() and hasPermission() below answer for
 * them there; direct boot and UserManager.isUserUnlocked() arrived with Android 7.0, so
 * unlocked() answers for them there too.
 */
final class Compat {
    private Compat() {
    }

    /** getSystemService(Class) is Android 6.0's; on Android 5 the same lookup goes by name. */
    @SuppressWarnings("unchecked")
    static <T> T service(Context ctx, Class<T> cls, String name) {
        if (Build.VERSION.SDK_INT >= 23) {
            return ctx.getSystemService(cls);
        }
        return (T) ctx.getSystemService(name);
    }

    /**
     * checkSelfPermission is Android 6.0's. Before it, permissions were granted at install time,
     * so the answer comes from the install-time check with our own pid/uid.
     */
    static boolean hasPermission(Context ctx, String perm) {
        if (Build.VERSION.SDK_INT >= 23) {
            return ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
        }
        return ctx.checkPermission(perm, Process.myPid(), Process.myUid())
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Starts PanelService: as a foreground service from Android 8.0, before that as any service. */
    static void startService(Context ctx, Intent service) {
        if (Build.VERSION.SDK_INT >= 26) {
            ctx.startForegroundService(service);
        } else {
            ctx.startService(service);
        }
    }

    /** A notification builder on the channel, which Android 8.0 and later require and before it do not have. */
    static Notification.Builder notification(Context ctx, String channel, String name) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = service(ctx, NotificationManager.class, Context.NOTIFICATION_SERVICE);
            nm.createNotificationChannel(new NotificationChannel(channel, name, NotificationManager.IMPORTANCE_LOW));
            return new Notification.Builder(ctx, channel);
        }
        return legacyBuilder(ctx);
    }

    @SuppressWarnings("deprecation")
    private static Notification.Builder legacyBuilder(Context ctx) {
        return new Notification.Builder(ctx).setPriority(Notification.PRIORITY_LOW);
    }

    /**
     * Whether the user's storage is unlocked. Fire OS 6 starts the home app before it is (direct boot).
     * Before Android 7.0 there is no direct boot and no isUserUnlocked(): storage is there from the
     * start, so the answer is always yes (and MainActivity's wait for ACTION_USER_UNLOCKED, an
     * Android 7.0 broadcast, is never reached).
     */
    static boolean unlocked(Context ctx) {
        if (Build.VERSION.SDK_INT < 24) {
            return true;
        }
        return ctx.getSystemService(UserManager.class).isUserUnlocked();
    }

    /** A small file whole (java.nio.file.Files.readAllBytes is Android 8.0's). */
    static byte[] readAll(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }
}
