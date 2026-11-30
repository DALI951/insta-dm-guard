# InstaDM Guard

Native Kotlin + Jetpack Compose Android companion app that turns the official Instagram app (`com.instagram.android`) into a **strict Direct Messages–only client**—preserving 100% of native push notifications, voice/video calls, and account safety while eliminating Reels, Stories, Explore, and Home feed scrolling.

## Features

- **Strictly Scoped Privacy & Battery:** `res/xml/accessibility_service_config.xml` monitors `packageNames="com.instagram.android"` exclusively. No other app is ever inspected.
- **Instant Auto-Open DMs & Inbox Bounce-Back:** Automatically clicks into Direct Messages whenever Instagram opens on the Home feed, Explore, or Profile—and bounces right back into the DM Inbox if you swipe Back from the Inbox.
- **Pure `#000000` Visual Transition Shield:** Flashes a clean OLED black shield (`SYSTEM_ALERT_WINDOW` with automatic fallback to `TYPE_ACCESSIBILITY_OVERLAY`, 400ms hard safety cap) during the ~200ms Feed → DM jump so you never see a single frame of the Home feed or Reels.
- **Reels & Feed Blocker + Single DM-Shared Media Option:** Blocks Reels everywhere by default (`GLOBAL_ACTION_BACK`), with an optional toggle to allow viewing 1 Reel or carousel post tapped inside a DM thread while blocking the first vertical scroll to a second item.
- **6-Step First-Use Setup Wizard:** Guides first-time setup for Android 13+ Restricted Settings unlock, Accessibility Service, Overlay permission, Unrestricted Battery, Notifications + Unknown App Installs, and Instagram DM-only Notification Channels.
- **5-Minute Pause & Impulse Friction:** Master ON/OFF toggle, `"Pause for 5 minutes"` live countdown backed by a background `AlarmManager` + ongoing countdown notification, and optional 5-second press-and-hold Impulse Friction.
- **In-App GitHub Releases Auto-Updater:** Checks `DALI951/insta-dm-guard` Releases automatically on launch (and manually anytime) and installs signed APK updates in place via `FileProvider`.

## Install

Download **[InstaDMGuard.apk](https://github.com/DALI951/insta-dm-guard/releases/latest/download/InstaDMGuard.apk)** from the [Latest Release](https://github.com/DALI951/insta-dm-guard/releases/latest) and follow the built-in 6-step setup wizard on first launch.

## Build from Source

```bash
# Run pure-JVM classifier, state machine, and version comparator unit tests
./gradlew :core:test

# Assemble Debug APK (requires Android SDK 35 & JDK 17)
./gradlew assembleDebug
```
