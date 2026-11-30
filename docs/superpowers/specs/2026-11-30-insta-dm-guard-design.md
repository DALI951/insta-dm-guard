# InstaDM Guard — Design Specification

**Date:** 2026-11-30  
**App Name:** InstaDM Guard  
**Package ID:** `com.dali951.instadmguard`  
**Repository:** `https://github.com/DALI951/insta-dm-guard` (Public)  
**Target Workspace:** `C:\Users\Dali\.gemini\antigravity\scratch\insta-dm-guard`

> [!IMPORTANT]
> Review this specification and let me know if you approve (or want any builder calls adjusted) so we can move into the implementation plan and build.

---

## 1. Intent & Why

Official Instagram (`com.instagram.android`) couples essential personal communication (Direct Messages, voice/video calls, media sharing, push notifications) with attention-hijacking algorithmic feeds (Home Feed, Reels, Explore, Stories). Modified third-party clients risk account bans and break push notifications, while browser wrappers sacrifice native call quality and reliability.

**InstaDM Guard** is a lightweight Kotlin + Jetpack Compose companion app using a strictly scoped Android `AccessibilityService` to turn the official Instagram app into a **Direct Messages–only client**—preserving 100% of native notifications, calls, and account safety while eliminating Reels, Explore, Stories, and Home feed scrolling.

---

## 2. Goals, Non-Goals, & Anti-Goals

### Goals
- **Scoped Privacy & Battery:** Monitor `com.instagram.android` exclusively; zero inspection of any other app.
- **Automatic DM Entry & Bounce-Back:** Jump straight into Direct Messages on launch (and bounce right back into the DM Inbox when swiping Back from the Inbox, requiring the Home gesture to leave Instagram).
- **Zero-Frame Feed Exposure:** Flash a pure `#000000` OLED black transition shield during Feed/Reels → DM transitions (`TYPE_APPLICATION_OVERLAY` with automatic fallback to `TYPE_ACCESSIBILITY_OVERLAY`, hiding immediately once DM nodes appear, 400ms hard safety timeout).
- **Strict Reels/Feed Blocker + Optional Single DM-Shared Item Mode:** Block Reels, Stories, Explore, and Feed everywhere by default, with a dashboard toggle (`allowSingleDmMedia`) allowing a single Reel or Feed Post (including horizontal carousel slides) tapped from inside a DM thread while blocking the first vertical scroll to a second item.
- **Complete 6-Step First-Use Setup Wizard:** Guide the user through Restricted Settings unlock (Android 13+), Accessibility Service, Overlay permission, Unrestricted Battery, Notifications + Unknown App Installs, and Instagram DM-only Notification Channels.
- **OLED Companion Dashboard & Pause Timer:** Master ON/OFF switch, `"Pause for 5 minutes"` live countdown backed by a foreground/alarm notification that reliably auto-resumes even when the app is closed, optional 5-second hold Impulse Friction, and Instagram notification channel shortcut.
- **Signed GitHub Releases CI/CD & Auto-Updater:** Dedicated release keystore configured via GitHub Secrets on `DALI951/insta-dm-guard`, automated APK build & GitHub Release publishing on push to `main`, and in-app update checks (on launch + manual button) with `FileProvider` in-place installation.

### Non-Goals
- Patching, decompiling, or intercepting `com.instagram.android` APK or network traffic.
- Monitoring any package outside `com.instagram.android`.
- External analytics, cloud accounts, or heavyweight networking dependencies.

### Anti-Goals (Must Never Happen)
- **Runaway Click Loops:** Accessibility callbacks must never spam clicks or interfere with typing, voice notes, camera attachments, calls, or chat settings inside DMs.
- **Stuck Black Screen:** The transition shield must never stay visible past 400ms or persist outside Instagram.
- **Signature Mismatch on Updates:** Every GitHub Release APK must share one persistent signing key so in-place updates never fail with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`.
- **Orphaned Pause State:** Protection must always re-enable after 5 minutes even if `MainActivity` is closed.

---

## 3. Tech Stack & Constraints

- **Platform:** Android `minSdk = 26` (Android 8.0) through `compileSdk = 35` / `targetSdk = 35`.
- **Toolchain:** Kotlin `2.0.21`, Jetpack Compose (Material 3, Compose BOM `2024.10.01`), AGP `8.7.2`, Gradle `8.11.1`, JDK 17 (`temurin`).
- **State Storage:** Jetpack `Preferences DataStore` (`1.1.1`) paired with an atomic `@Volatile` in-memory `GuardSettings` snapshot for `<0.1ms` lock-free reads inside `onAccessibilityEvent()`.
- **Updater HTTP:** Zero-dependency `HttpURLConnection` + `org.json.JSONObject` + `FileProvider`.

---

## 4. Architectural Approaches Considered

| Approach | Summary | Trade-off & Verdict |
|---|---|---|
| **A. Single-Process Reactive `DataStore` + Atomic Snapshot + Pure-Kotlin Classifier (Chosen)** | UI and `InstagramGuardService` share one process; `DataStore` drives Compose `Flow`s while updating an atomic `@Volatile` snapshot; pure-Kotlin `InstagramScreenClassifier` handles node classification. | Instant toggle/pause reaction, zero IPC lag, 100% unit-testable node rules. **Selected.** |
| **B. Split-Process (`:guard`) + `ContentProvider` IPC** | Runs `AccessibilityService` in an isolated OS process and syncs preferences over IPC. | Adds IPC latency and complexity for negligible RAM savings. Rejected. |
| **C. Intent Deep-Link Wrapper (`instagram://direct-inbox`)** | Uses deep-link shortcuts instead of clicking the DM icon, with Accessibility only pressing `BACK` on Reels. | Fails when opening native Instagram directly or bouncing back into DMs on Back gesture. Rejected. |

---

## 5. System Architecture & Component Specification

```mermaid
flowchart TD
    IG["com.instagram.android Events"] --> SVC["InstagramGuardService"]
    PREFS["GuardPreferencesRepository (DataStore + @Volatile Snapshot)"] --> SVC
    UI["MainActivity (OLED Compose UI + 6-Step Wizard)"] <--> PREFS
    PAUSE["PauseTimerService + PauseAlarmReceiver"] <--> PREFS
    SVC --> CLS["InstagramScreenClassifier (Pure Kotlin)"]
    CLS -->|DM_INBOX / DM_THREAD / DM_AUXILIARY| SAFE["Hide Black Shield & Allow"]
    CLS -->|REELS / SINGLE_POST| REEL_CHECK{"allowSingleDmMedia & from DM_THREAD & not scrolled vertically?"}
    REEL_CHECK -->|Yes| SAFE
    REEL_CHECK -->|No| BACK["Show Black Shield + GLOBAL_ACTION_BACK"]
    CLS -->|OUTSIDE_DM| NAV["Show Black Shield + Click DM Button / Home Bridge"]
    GH["GitHub Releases (DALI951/insta-dm-guard)"] <--> UPD["GitHubUpdater + FileProvider"]
    UPD <--> UI
```

### 5.1 Accessibility Service Config (`res/xml/accessibility_service_config.xml`)
- `android:packageNames="com.instagram.android"`
- `android:accessibilityEventTypes="typeWindowStateChanged|typeWindowContentChanged|typeViewScrolled"` *(Builder Call: `typeViewScrolled` enables immediate detection of vertical scrolling away from an allowed DM-shared Reel/Post).*
- `android:canRetrieveWindowContent="true"`
- `android:accessibilityFlags="flagReportViewIds|flagIncludeNotImportantViews"`
- `android:notificationTimeout="80"`

### 5.2 Multi-Locale & Structural Screen Classifier (`InstagramScreenClassifier.kt`)
Walks `AccessibilityNodeInfo` (bounded to 450 nodes / depth 28) into pure-Kotlin `UiNode` snapshots—matching **resource IDs first**, **multi-locale accessibility tokens second** (*Builder Call: English, French, and Arabic token sets*), and **screen-bounds geometry fallbacks third** (e.g., top-right quadrant action button when Litho strips IDs):

1. **`DM_AUXILIARY` (Safe DM Subflows):**
   - Active DM voice/video calls (`ig_call`, `call_controls`, `rtc_call`, `"End call"`/`"Mute"`).
   - In-DM camera & gallery media attachment pickers (`direct_camera`, `gallery_picker`, `media_picker`).
   - Direct user search / new message sheet (`direct_search`, `recipient_picker`).
   - *Builder Call:* **Thread Details / Group Settings** (`direct_thread_detail`, mute/members/chat-search screen—without granting `DM_THREAD`'s single-media allowance if the user taps `"Profile"` from there) and **In-App Browser (`BrowserLite` / `iab_`)** when opened directly from a DM thread link.
2. **`REELS`:**
   - Selected `"Reels"` bottom tab (`isSelected`), `clips_viewer` / `reel_viewer` / `clips_video_container` IDs, `"Reel by ..."` (and FR/AR equivalents) descriptions, or Reels audio/remix controls. Extracts `itemSignature` (author/description) to detect vertical swipe to a second Reel.
3. **`DM_THREAD`:**
   - Message composer (`"Message..."` / FR `"Votre message..."` / AR `"مراسلة..."`, `row_thread_composer`, `direct_thread`, `message_list`).
4. **`DM_INBOX`:**
   - Direct inbox IDs (`direct_inbox`, `thread_list`, `row_inbox`), Direct folder tabs (`"Primary"`, `"General"`, `"Requests"` + FR/AR equivalents), or Direct `"Search"` bar paired with `"Messages"`/`"Notes"` header when no bottom feed tab is selected.
5. **`SINGLE_POST` *(Refined for `allowSingleDmMedia`)*:**
   - Contextual single Feed Post viewer opened without the main Home Feed tab (`row_feed_photo` / `media_group` / contextual post header without `main_feed` tab selection). Distinguishes horizontal carousel `ViewPager` swipes (allowed across slides 1..N of that post) from vertical `RecyclerView` scrolling into recommended posts (blocked).
6. **`OUTSIDE_DM` (Home Feed, Explore, Profile, Stories):**
   - Any other screen inside Instagram. Extracts `dmButtonNode` (top-bar Direct/Messenger icon) and `homeTabNode` (bottom `"Home"` tab bridge when on Explore/Profile).

### 5.3 Guard State Machine (`InstagramGuardService.kt`)
- **Master / Pause Bypass:** Immediately hides shield and exits when `!masterEnabled || now < pauseUntilEpochMs`.
- **400ms Cooldown:** Enforces `ACTION_COOLDOWN_MS = 400L` between automated `ACTION_CLICK` / `GLOBAL_ACTION_BACK` actions.
- **Safe DM States (`DM_INBOX`, `DM_THREAD`, `DM_AUXILIARY`):** Immediately hides the black shield; updates `lastSafeState` (only `DM_THREAD` arms single-DM-media entry).
- **Reels & Single Post Handling:**
  - Default (`allowSingleDmMedia == false`): Any `REELS` state triggers Black Shield + `GLOBAL_ACTION_BACK` (and subsequent DM auto-click if it lands on Feed).
  - Optional (`allowSingleDmMedia == true`): Entering `REELS` or `SINGLE_POST` directly from `DM_THREAD` within `2500ms` allows viewing that single item (including horizontal carousel swipes on `SINGLE_POST`). Vertical scrolling (`TYPE_VIEW_SCROLLED` on a vertical list/pager after a `600ms` entry settle window, or `itemSignature` changing to a second Reel/post) immediately fires Black Shield + `GLOBAL_ACTION_BACK` back to the DM thread. Stories remain strictly blocked.
- **Outside DMs & DM Inbox Back-Bounce:**
  - Shows Black Shield immediately (when `visualShieldEnabled == true`).
  - Clicks `dmButtonNode` if visible (including bouncing right back into DM Inbox when the user swipes Back from DM Inbox onto Home Feed).
  - Otherwise clicks `homeTabNode` (from Explore/Profile) so the top-bar DM button appears on the next event, or fires `GLOBAL_ACTION_BACK` if inside a modal/Story.

### 5.4 Black Shield Overlay (`BlackShieldController.kt`)
- Pure `#000000` full-screen non-touchable, non-focusable view (`FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN | FLAG_LAYOUT_NO_LIMITS`).
- Uses `TYPE_APPLICATION_OVERLAY` when `Settings.canDrawOverlays(context)` is granted; falls back automatically to `TYPE_ACCESSIBILITY_OVERLAY`.
- Dismisses immediately when any safe DM state loads, with a hard `400ms` auto-hide timer and unconditional cleanup on `onInterrupt()` / `onDestroy()`.

### 5.5 Background Pause Timer (`PauseTimerService.kt` + `PauseAlarmReceiver.kt`)
- Sets `pauseUntilEpochMs = now + 300_000L`, schedules an `AlarmManager` wakeup (`PauseAlarmReceiver`) as OS-kill insurance, and runs a lightweight foreground countdown notification (`"InstaDM Guard Paused — MM:SS remaining"`) with an instant `"Resume Now"` notification action.

### 5.6 First-Use Wizard & OLED Dashboard (`MainActivity.kt`)
- **6-Step Interactive Setup Wizard** (live `ON_RESUME` permission detection):
  1. Android 13+ Restricted Settings helper (`ACTION_APPLICATION_DETAILS_SETTINGS`).
  2. Accessibility Service (`ACTION_ACCESSIBILITY_SETTINGS`).
  3. Overlay Permission (`ACTION_MANAGE_OVERLAY_PERMISSION`).
  4. Unrestricted Battery (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`).
  5. Notifications (`POST_NOTIFICATIONS`) & Install Unknown Apps (`ACTION_MANAGE_UNKNOWN_APP_SOURCES`).
  6. Instagram DM-only Notification Channels (`ACTION_APP_NOTIFICATION_SETTINGS` for `com.instagram.android`).
- **OLED-Dark Dashboard:**
  - **Service Status Card** (live status pill + Accessibility button + health badges).
  - **Guard Toggle & 5-Minute Pause Card** (Master ON/OFF, `"Pause for 5 minutes"` live countdown, plus 5-second press-and-hold animation when *Impulse Friction* is enabled).
  - **Protection Rules Card** (*Pure-Black Transition Shield*, *Allow Single DM-Shared Reel/Post*, *5-Second Hold Impulse Friction*).
  - **Instagram Notification Channels Shortcut Card** (one-tap deep link + channel checklist).
  - **GitHub Releases Auto-Updater Card** (auto-check on launch + manual `"Check for Updates"`, release notes, progress bar download, `FileProvider` install).

### 5.7 GitHub Repo, Signing Keystore, & Release CI (`.github/workflows/release.yml`)
- Public repo `DALI951/insta-dm-guard` initialized locally and pushed via `gh`.
- Dedicated RSA-2048 keystore (`release.jks`) generated via JDK 17 `keytool` and uploaded to GitHub Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).
- GitHub Actions runs unit tests + signed release build on push to `main` / `workflow_dispatch` and publishes `InstaDMGuard.apk` + `InstaDMGuard-v1.0.<run>.apk` to GitHub Releases (`--latest`).
