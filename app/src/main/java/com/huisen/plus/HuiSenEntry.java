package com.huisen.plus;

import android.app.Activity;
import android.widget.Toast;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Non-invasive diagnostics. This module never changes audio samples or effect parameters. */
public final class HuiSenEntry implements IXposedHookLoadPackage {
    private static final String TARGET = "com.kwai.hisense";
    private static final String TAG = "[HuiSenPlus] ";
    private static final ConcurrentHashMap<String, AtomicInteger> COUNTS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Boolean> DISCOVERED = new ConcurrentHashMap<>();
    private static final AtomicBoolean APP_TOAST = new AtomicBoolean(false);
    private static final AtomicBoolean RECORD_TOAST = new AtomicBoolean(false);
    private static final AtomicBoolean PLAYBACK_TOAST = new AtomicBoolean(false);
    private static volatile WeakReference<Activity> currentActivity = new WeakReference<>(null);

    @Override public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam p) {
        if (!TARGET.equals(p.packageName)) return;
        XposedBridge.log(TAG + "loaded in " + p.packageName + " / " + p.processName);
        observeActivities();
        discoverAudioClasses();
        hook(p.classLoader, "com.kwai.sun.hisense.ui.record.ktv.callback.KtvAudioFrameObserver",
            "onRecordFrame", "record", byte[].class, int.class, int.class, int.class, int.class);
        hook(p.classLoader, "com.kwai.sun.hisense.ui.record.ktv.callback.KtvAudioFrameObserver",
            "onPlaybackFrame", "playback", byte[].class, int.class, int.class, int.class, int.class);
    }

    /** Find the actual runtime class names and method signatures instead of assuming package paths. */
    private static void discoverAudioClasses() {
        try {
            XposedHelpers.findAndHookMethod(ClassLoader.class, "loadClass", String.class,
                new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        if (p.hasThrowable() || !(p.getResult() instanceof Class)) return;
                        String name = (String) p.args[0];
                        if (name == null) return;
                        String simple = name.substring(name.lastIndexOf('.') + 1);
                        if (!("AudioEffect".equals(simple) || "AudioRecorder".equals(simple)
                                || "KtvAudioFrameObserver".equals(simple))) return;
                        if (DISCOVERED.putIfAbsent(name, Boolean.TRUE) != null) return;
                        Class<?> type = (Class<?>) p.getResult();
                        XposedBridge.log(TAG + "DISCOVERED CLASS " + name);
                        try {
                            StringBuilder visible = new StringBuilder("接口发现：").append(simple).append("\\n");
                            int shown = 0;
                            for (Method m : type.getDeclaredMethods()) {
                                StringBuilder sig = new StringBuilder();
                                sig.append(m.getReturnType().getSimpleName()).append(' ')
                                   .append(m.getName()).append('(');
                                Class<?>[] types = m.getParameterTypes();
                                for (int i = 0; i < types.length; i++) {
                                    if (i > 0) sig.append(", ");
                                    sig.append(types[i].getSimpleName());
                                }
                                sig.append(')');
                                XposedBridge.log(TAG + "SIGNATURE " + name + " -> " + sig);
                                String methodName = m.getName().toLowerCase();
                                if (methodName.contains("gain") || methodName.contains("volume")
                                        || methodName.contains("audioeffect") || methodName.contains("equalizer")
                                        || methodName.contains("compressor") || methodName.contains("reverb")
                                        || methodName.contains("record") || methodName.contains("decibel")) {
                                    if (shown < 7) {
                                        visible.append(sig).append("\\n");
                                        shown++;
                                    }
                                }
                            }
                            if (shown == 0) visible.append("已发现类，暂未筛到关键方法");
                            showToast(visible.toString());
                        } catch (Throwable t) {
                            XposedBridge.log(TAG + "signature scan failed " + name + ": " + t);
                        }
                    }
                });
            XposedBridge.log(TAG + "runtime audio class discovery armed");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "class discovery hook failed: " + t);
        }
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
