package com.google.android.projection.gearhead.xunlocked;

import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class Su {

    private static final String LOG_TAG = "AndroidAuto-LauncherUnlocked";
    private static final String AA_PKG = "com.google.android.projection.gearhead";

    /** Outcome of a command run as SuperUser */
    public enum Result {
        /** The command ran and reported no error */
        SUCCESS,
        /** su is missing, or the root request was rejected (e.g. by Magisk) */
        ROOT_DENIED,
        /** The command ran as root but failed (e.g. activity not found) */
        FAILED
    }

    /**
     * Run a command as SuperUser. Blocking: do not call it from the UI thread.
     *
     * @param cmd Command to run
     * @return The outcome of the command
     */
    public static Result runCommand(String cmd) {
        Process su;
        try {
            su = Runtime.getRuntime().exec("su");
        } catch (IOException e) {
            Log.e(LOG_TAG, "su not available: " + e);
            return Result.ROOT_DENIED;
        }

        try (DataOutputStream stdin = new DataOutputStream(su.getOutputStream())) {
            // Print a marker as root first: it is only printed if root was granted
            stdin.writeBytes("echo ROOT_OK\n");
            stdin.writeBytes(cmd + " 2>&1\n");
            stdin.writeBytes("exit $?\n");
            stdin.flush();
        } catch (IOException e) {
            // su exits as soon as the request is rejected, closing its stdin
            Log.e(LOG_TAG, "Could not write to su: " + e);
        }

        String stdout = readAll(su.getInputStream());
        String stderr = readAll(su.getErrorStream());
        int exitCode;
        try {
            exitCode = su.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            su.destroy();
            return Result.FAILED;
        }

        Log.i(LOG_TAG, "su [" + cmd + "] exit=" + exitCode
            + " stdout=" + stdout.trim() + " stderr=" + stderr.trim());

        if (!stdout.contains("ROOT_OK")) return Result.ROOT_DENIED;
        // `am start` returns 0 even when it prints an error
        if (exitCode != 0 || stdout.contains("Error") || stdout.contains("Exception")
                || stdout.contains("Permission Denial")) {
            return Result.FAILED;
        }
        return Result.SUCCESS;
    }

    /**
     * Launch a package activity as SuperUser. Blocking: do not call it from the UI thread.
     *
     * @param packageName Name of the package
     * @param activityName Name of the activity
     * @return The outcome of the launch
     */
    public static Result launchActivity(String packageName, String activityName) {
        return runCommand("am start -n " + packageName + "/" + activityName);
    }

    /**
     * Launch an Android Auto activity as SuperUser. Blocking: do not call it from the UI thread.
     *
     * @param activityName Name of the activity
     * @return The outcome of the launch
     */
    public static Result launchAndroidAutoActivity(String activityName) {
        return launchActivity(AA_PKG, activityName);
    }

    private static String readAll(InputStream stream) {
        try (InputStream in = stream) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
            return out.toString(StandardCharsets.UTF_8.name());
        } catch (IOException e) {
            return "";
        }
    }
}
