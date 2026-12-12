package com.huisen.plus;

import android.os.Process;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Diagnostic-only prototype. It observes hooks; it never alters or relays PCM audio. */
public final class HuiSenEntry implements IXposedHookLoadPackage {
    private static final String TARGET = "com.kwai.hisense";
    private static final String TAG = "[HuiSenMicShare] ";
    private static final ConcurrentHashMap<String, AtomicInteger> COUNTS = new ConcurrentHashMap<>();

    @Override public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam lp) {
        if (!TARGET.equals(lp.packageName)) return;

        XposedBridge.log(TAG + "loaded package=" + lp.packageName
                + " process=" + lp.processName
                + " uid=" + Process.myUid()
                + " pid=" + Process.myPid());

        hook(lp.classLoader, "com.kwai.sun.hisense.ui.record.ktv.callback.KtvAudioFrameObserver",
                "onRecordFrame", byte[].class, int.class, int.class, int.class, int.class);
        hook(lp.classLoader, "com.kwai.sun.hisense.ui.record.ktv.callback.KtvAudioFrameObserver",
                "onPlaybackFrame", byte[].class, int.class, int.class, int.class, int.class);
        hook(lp.classLoader, "com.kwai.incubation.audioengine.audiorecorder.AudioRecorder", "startAudioRecord");
        hook(lp.classLoader, "com.kwai.incubation.audioengine.audiorecorder.AudioRecorder", "getVocalGain");
        hook(lp.classLoader, "com.kwai.incubation.audioengine.audiorecorder.AudioRecorder", "getVocalVolume");

        hook(lp.classLoader, "android.media.AudioRecord", "startRecording");
        hook(lp.classLoader, "android.media.AudioRecord", "getRecordingState");
        hook(lp.classLoader, "android.media.AudioRecord", "isClientSilenced");
    }

    private static void hook(ClassLoader loader, String className, String method, Object... params) {
        final String key = className + "#" + method;
        try {
            Object[] args = new Object[params.length + 1];
            System.arraycopy(params, 0, args, 0, params.length);
            args[args.length - 1] = new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    AtomicInteger n = COUNTS.computeIfAbsent(key, k -> new AtomicInteger());
                    int count = n.incrementAndGet();
                    if (count == 1 || count % 50 == 0 || "isClientSilenced".equals(method)) {
                        String extra = "";
                        if (p.hasThrowable()) {
                            XposedBridge.log(TAG + key + " threw " + p.getThrowable());
                        } else {
                            XposedBridge.log(TAG + "uid=" + Process.myUid()
                                    + " pid=" + Process.myPid()
                                    + " " + key + " hit#" + count
                                    + " result=" + String.valueOf(p.getResult()) + extra);
                        }
                    }
                }
            };
            XposedHelpers.findAndHookMethod(className, loader, method, args);
            XposedBridge.log(TAG + "hooked " + key);
        } catch (Throwable t) {
            XposedBridge.log(TAG + "hook failed " + key + ": " + t);
        }
    }
}
