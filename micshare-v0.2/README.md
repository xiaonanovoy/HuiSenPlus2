# HuiSen MicShare v0.2 — LSPosed diagnostic prototype

Target package: `com.kwai.hisense`; target app version in supplied project context: `3.172.1.351609`.

## Scope
- Logs package process name, UID and PID in each HuiSen process.
- Attempts observation hooks for Android `AudioRecord.startRecording()`, `getRecordingState()` and `isClientSilenced()`.
- Retains diagnostic hooks for HuiSen KTV record/playback frame callbacks and recorder methods.
- Logs to LSPosed/Xposed log.

## Important limitation
This is an application-layer diagnostic prototype only. It does **not** share microphone PCM between app instances, bypass Android recording arbitration, alter AudioPolicy/AudioFlinger, or change microphone data. It is intended to establish whether each HuiSen process loads the hooks and what recording state is observable.

A hook failure is logged and does not by itself imply a device fault. Android framework/vendor implementations may differ.

## Build
Requires JDK 17, Android SDK platform 35, Android Gradle Plugin 8.5.2, Gradle 8.7 and network access to Maven repositories.

```bash
gradle assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`.

## Test
1. Build and install the APK.
2. Enable it in LSPosed; scope only `com.kwai.hisense`.
3. Force-stop and reopen both HuiSen instances.
4. Start recording in both instances.
5. Search LSPosed logs for `[HuiSenMicShare]`; capture `loaded`, `isClientSilenced`, `startRecording` and `hook failed` lines.

No partition, boot image, vendor file, AudioPolicy XML, app data, or account data is modified by this source.