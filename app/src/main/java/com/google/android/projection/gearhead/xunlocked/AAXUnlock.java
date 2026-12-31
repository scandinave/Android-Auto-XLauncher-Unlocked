package com.google.android.projection.gearhead.xunlocked;

import static de.robv.android.xposed.XposedBridge.log;

import android.content.pm.InstallSourceInfo;
import android.os.Build;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Make Android Auto believe every app was installed by the Google Play Store,
 * so that it lists 3rd party apps that were side-loaded or installed from F-Droid & co.
 * Only the Android Auto process is hooked, no file of Android Auto is modified.
 */
public class AAXUnlock implements IXposedHookLoadPackage {
    private static final String AA_PKG = "com.google.android.projection.gearhead";
    private static final String GPLAY_PKG = "com.android.vending";

    /** Replace the result of the hooked method with the Play Store package name */
    private static final XC_MethodHook RETURN_GPLAY = new XC_MethodHook() {
        @Override
        protected void afterHookedMethod(MethodHookParam param) {
            param.setResult(GPLAY_PKG);
        }
    };

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!AA_PKG.equals(lpparam.packageName)) return;
        log("AAXUnlock: hooking package " + AA_PKG + " (API " + Build.VERSION.SDK_INT + ")");

        // Legacy API (deprecated since API 30, still used by some code paths).
        // PackageManager.getInstallerPackageName is abstract: hook the implementation.
        hook("android.app.ApplicationPackageManager", lpparam.classLoader,
            "getInstallerPackageName", String.class);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            hook(InstallSourceInfo.class, "getInitiatingPackageName");
            hook(InstallSourceInfo.class, "getInstallingPackageName");
            hook(InstallSourceInfo.class, "getOriginatingPackageName");
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            hook(InstallSourceInfo.class, "getUpdateOwnerPackageName");
        }
    }

    private static void hook(Class<?> clazz, String method, Object... parameterTypes) {
        try {
            Object[] args = new Object[parameterTypes.length + 1];
            System.arraycopy(parameterTypes, 0, args, 0, parameterTypes.length);
            args[parameterTypes.length] = RETURN_GPLAY;
            XposedHelpers.findAndHookMethod(clazz, method, args);
            log("AAXUnlock: hooked " + clazz.getSimpleName() + "." + method);
        } catch (Throwable t) {
            log("AAXUnlock: could not hook " + clazz.getSimpleName() + "." + method + ": " + t);
        }
    }

    private static void hook(String className, ClassLoader classLoader, String method,
                             Object... parameterTypes) {
        try {
            hook(XposedHelpers.findClass(className, classLoader), method, parameterTypes);
        } catch (Throwable t) {
            log("AAXUnlock: class " + className + " not found: " + t);
        }
    }
}
