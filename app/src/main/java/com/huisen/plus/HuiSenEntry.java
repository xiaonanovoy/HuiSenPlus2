package com.huisen.plus;

import android.app.Activity;
import android.widget.Toast;
import java.lang.ref.WeakReference;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Visible, non-invasive diagnostics. Audio samples are never modified. */
public final class HuiSenEntry implements IXposedHookLoadPackage {
    private static final String TARGET = "com.kwai.hisense";
    private static final String TAG = "[HuiSenPlus] ";
    private static final ConcurrentHashMap<String, AtomicInteger> COUNTS = new ConcurrentHashMap<>();
    private static final AtomicBoolean APP_TOAST = new AtomicBoolean(false);
    private static final AtomicBoolean RECORD_TOAST = new AtomicBoolean(false);
    private static final AtomicBoolean PLAYBACK_TOAST = new AtomicBoolean(false);
    private static volatile WeakReference<Activity> currentActivity = new WeakReference<>(null);

    @Override public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam p) {
        if (!TARGET.equals(p.packageName)) return;
        XposedBridge.log(TAG + "loaded in " + p.packageName + " / " + p.processName);
        observeActivities();
        hook(p.classLoader, "com.kwai.sun.hisense.ui.record.ktv.callback.KtvAudioFrameObserver",
            "onRecordFrame", "record", byte[].class, int.class, int.class, int.class, int.class);
        hook(p.classLoader, "com.kwai.sun.hisense.ui.record.ktv.callback.KtvAudioFrameObserver",
            "onPlaybackFrame", "playback", byte[].class, int.class, int.class, int.class, int.class);
        hook(p.classLoader, "com.kwai.incubation.audioengine.audiorecorder.AudioRecorder",
            "startAudioRecord", "record-start");
        hook(p.classLoader, "com.kwai.incubation.audioengine.audiorecorder.AudioRecorder",
            "getVocalGain", "gain");
        hook(p.classLoader, "com.kwai.incubation.audioengine.audiorecorder.AudioRecorder",
            "getVocalVolume", "volume");
    }

    private static void observeActivities() {
        try {
            XposedHelpers.findAndHookMethod(Activity.class, "onResume", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    Activity a = (Activity) p.thisObject;
                    currentActivity = new WeakReference<>(a);
                    if (APP_TOAST.compareAndSet(false, true))
                        showToast("回森助手已注入，正在等待录音测试");
                }
            });
            XposedBridge.log(TAG + "hooked Activity#onResume");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "activity observer failed: " + t);
        }
    }

    private static void hook(ClassLoader loader, String className, String method,
                             String label, Object... params) {
        final String key = className + "#" + method;
        try {
            Object[] args = new Object[params.length + 1];
            System.arraycopy(params, 0, args, 0, params.length);
            args[args.length - 1] = new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    AtomicInteger counter = COUNTS.computeIfAbsent(key, k -> new AtomicInteger());
                    int count = counter.incrementAndGet();
                    if (count == 1 || count % 100 == 0) {
                        StringBuilder extra = new StringBuilder();
                        if (p.args != null) for (int i = 0; i < p.args.length; i++) {
                            Object v = p.args[i];
                            if (v instanceof byte[]) extra.append(" arg").append(i).append("Bytes=").append(((byte[]) v).length);
                            else if (v instanceof Integer) extra.append(" arg").append(i).append("=").append(v);
                        }
                        if (p.hasThrowable()) XposedBridge.log(TAG + key + " threw " + p.getThrowable());
                        else XposedBridge.log(TAG + key + " hit#" + count + extra
                            + (p.getResult() != null ? " result=" + p.getResult() : ""));
                    }
                    if (count == 1) {
                        if ("record".equals(label) && RECORD_TOAST.compareAndSet(false, true))
                            showToast("检测成功：已收到回森录音音频数据");
                        else if ("playback".equals(label) && PLAYBACK_TOAST.compareAndSet(false, true))
                            showToast("已检测到回放音频数据");
                        else if ("record-start".equals(label))
                            showToast("回森录音启动接口已触发");
                        else if ("gain".equals(label) || "volume".equals(label))
                            XposedBridge.log(TAG + label + " getter observed: " + p.getResult());
                    }
                }
            };
            XposedHelpers.findAndHookMethod(className, loader, method, args);
            XposedBridge.log(TAG + "hooked " + key);
        } catch (Throwable t) {
            XposedBridge.log(TAG + "hook failed " + key + ": " + t);
        }
    }

    private static void showToast(final String message) {
        final Activity a = currentActivity.get();
        if (a == null) return;
        try { a.runOnUiThread(() -> Toast.makeText(a, message, Toast.LENGTH_LONG).show()); }
        catch (Throwable t) { XposedBridge.log(TAG + "toast failed: " + t); }
    }
}
