# SaatvikWater

Hydration reminder for Saatvik. When a reminder is due, the app turns the screen on, shows **Time to Hydrate, SAATVIK!** over the lock screen and other apps, and speaks **SAATVIK, drink water!**

## What it does

- Exact alarms with `AlarmManager.setExactAndAllowWhileIdle()`, restored after reboot (`BOOT_COMPLETED`).
- Lock-screen popup (`setShowWhenLocked`, `setTurnScreenOn`, full-screen intent, display-over-apps).
- Foreground voice service (`foregroundServiceType="mediaPlayback"`) using `TextToSpeech`.
- Repeat every 5 seconds until **I Drank Water** or **Snooze 10 Min**.
- Skips speech during a phone call (`MODE_IN_CALL` / `MODE_IN_COMMUNICATION`) and ducks other audio with `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`.
- Daily goal, +250 ml, and settings saved with DataStore. Quiet hours are never used to wake the phone.

`USE_EXACT_ALARM` is declared so a sideloaded APK can fire on time. If you later publish on Google Play, remove that permission and keep `SCHEDULE_EXACT_ALARM` only.

## GitHub Actions APK

Push this folder as the **root** of a GitHub repository (the `main` branch). The workflow uses JDK 17 and `gradle/actions/setup-gradle@v4`, so you do not need to commit `gradle-wrapper.jar`.

1. Create an empty GitHub repository.
2. Upload every file in this project, including `.github/workflows/build-apk.yml`.
3. Open the **Actions** tab and wait for **Build APK**.
4. Download the **app-debug-apk** artifact. Inside it is `app-debug.apk`.
5. Install that APK, then on the dashboard grant notifications, exact alarms, display over other apps, full-screen intents, and unrestricted battery.

The first screen has **Test Popup & Voice Now** so you can hear the phrase without waiting for the interval.
