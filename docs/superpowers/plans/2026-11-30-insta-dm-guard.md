# InstaDM Guard Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build and publish **InstaDM Guard** (`com.dali951.instadmguard`), a native Kotlin + Jetpack Compose companion app that converts official Instagram (`com.instagram.android`) into a strict Direct Messages–only client with first-use permission onboarding, a pure-black transition shield, a 5-minute pause timer, and signed GitHub Releases auto-updates.

**Architecture:** Multi-module Gradle setup where `:core` (`org.jetbrains.kotlin.jvm`) contains the zero-Android-dependency `InstagramScreenClassifier`, `GuardDecisionEngine`, and `VersionComparator` (unit-tested locally on JDK 17), and `:app` (`com.android.application`) hosts `InstagramGuardService`, `BlackShieldController`, `GuardPreferencesRepository` (Jetpack `DataStore` + `@Volatile` snapshot), `PauseTimerService`, `GitHubUpdater`, and the OLED Compose UI (`MainActivity`).

**Tech Stack:** Kotlin `2.0.21`, Jetpack Compose Material 3 (BOM `2024.10.01`), Preferences DataStore `1.1.1`, AGP `8.7.2`, Gradle `8.11.1`, JDK 17, JUnit `4.13.2`, GitHub Actions + `gh` Releases.

**Spec:** `docs/superpowers/specs/2026-11-30-insta-dm-guard-design.md` (mirrored from `C:\Users\Dali\.gemini\antigravity\brain\c414193d-54d2-4ada-a782-66eef6fd593a\insta-dm-guard-design.md`)

## Global Constraints

- Target package monitored by `AccessibilityService`: `com.instagram.android` ONLY.
- Application ID & namespace: `com.dali951.instadmguard`, `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, JVM target `17`.
- Android 11+ package visibility: declare `<queries><package android:name="com.instagram.android" /></queries>` in `AndroidManifest.xml` so launching Instagram and checking installation status succeed on SDK 30–35.
- Action debounce cooldown: `400L` ms (`ACTION_COOLDOWN_MS = 400L`).
- Black transition shield: pure `#000000`, `TYPE_APPLICATION_OVERLAY` when `Settings.canDrawOverlays` is true else `TYPE_ACCESSIBILITY_OVERLAY`, hard safety auto-hide timeout `400L` ms.
- Public GitHub repository: `DALI951/insta-dm-guard` with persistent release keystore secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) and stable release asset `InstaDMGuard.apk`.

## Review Focus

1. **Direct Search Bar Focus Inside Inbox:** Focusing the `"Search"` input inside Direct hides the `"Primary"`/`"General"` folder tabs; `InstagramScreenClassifier` must classify it as `DM_AUXILIARY` rather than `OUTSIDE_DM` so typing a contact name never bounces the user out (tested in Task 2).
2. **Reel Caption Containing `"Message"` / `"Send message"`:** A Reel overlay or caption containing `"Message"` must still classify as `REELS` rather than `DM_THREAD` or `OUTSIDE_DM` (tested in Task 2).
3. **Burst Accessibility Events Within 400ms Cooldown:** Rapid `TYPE_WINDOW_CONTENT_CHANGED` bursts while Instagram animates from Feed to DM Inbox must not fire duplicate clicks or drop the black shield before `DM_INBOX` arrives (tested in Task 3).
4. **Horizontal Carousel Swipe vs Vertical Scroll on Single Shared Post:** When `allowSingleDmMedia` is enabled, horizontal `TYPE_VIEW_SCROLLED` events across slides `1..N` of a single shared post must be allowed, while vertical scrolling into recommended posts triggers `GLOBAL_ACTION_BACK` (tested in Task 3).
5. **Multi-Digit GitHub Release Run Numbers (`1.0.9` vs `v1.0.10`):** Version comparison must parse integer segments numerically rather than lexicographically so update checks remain accurate past run #9 (tested in Task 4).

---

### Task 1: Workspace, Multi-Module Gradle Bootstrap (`:core` + `:app`), & Spec Commit

**Files:**
- Create: `C:\Users\Dali\.gemini\antigravity\scratch\insta-dm-guard\.gitignore`
- Create: `C:\Users\Dali\.gemini\antigravity\scratch\insta-dm-guard\settings.gradle.kts`
- Create: `C:\Users\Dali\.gemini\antigravity\scratch\insta-dm-guard\build.gradle.kts`
- Create: `C:\Users\Dali\.gemini\antigravity\scratch\insta-dm-guard\gradle.properties`
- Create: `C:\Users\Dali\.gemini\antigravity\scratch\insta-dm-guard\gradlew`, `gradlew.bat`, `gradle/wrapper/*`
- Create: `C:\Users\Dali\.gemini\antigravity\scratch\insta-dm-guard\core\build.gradle.kts`
- Create: `C:\Users\Dali\.gemini\antigravity\scratch\insta-dm-guard\app\build.gradle.kts`
- Create: `C:\Users\Dali\.gemini\antigravity\scratch\insta-dm-guard\docs\superpowers\specs\2026-11-30-insta-dm-guard-design.md`
- Create: `C:\Users\Dali\.gemini\antigravity\scratch\insta-dm-guard\docs\superpowers\plans\2026-11-30-insta-dm-guard.md`

**Interfaces:**
- Produces: Gradle build with `:core` (`org.jetbrains.kotlin.jvm`) and `:app` (`com.android.application` depending on `implementation(project(":core"))`), supporting `-PcoreOnly=true` when `ANDROID_HOME` is unset locally while including both `:core` and `:app` by default.

- [ ] **Step 1: Initialize git repository and commit spec + plan**
  Initialize `git init -b main` in `C:\Users\Dali\.gemini\antigravity\scratch\insta-dm-guard`, copy the approved spec and plan into `docs/superpowers/`, and configure `.gitignore` (excluding `.gradle/`, `build/`, `.keystore/`, `local.properties`, `.superpowers/`).

- [ ] **Step 2: Create Gradle 8.11.1 wrapper and `:core` + `:app` build scripts**
  Copy verified Gradle 8.11.1 wrapper files from `pixel-dimmer/gradle/wrapper`, configure `settings.gradle.kts` (`rootProject.name = "InstaDMGuard"`, always `include(":core")`, and `if (providers.gradleProperty("coreOnly").orNull != "true") include(":app")`), `core/build.gradle.kts` (Kotlin JVM 17 + `junit:4.13.2`), and `app/build.gradle.kts` (AGP `8.7.2`, Compose BOM `2024.10.01`, `datastore-preferences:1.1.1`, `ciVersionCode`/`ciVersionName`, `KEYSTORE_FILE` release signing fallback to debug).

- [ ] **Step 3: Verify `:core` Gradle test task executes cleanly**
  Run: `.\gradlew.bat :core:test -PcoreOnly=true --no-daemon`
  Expected: `BUILD SUCCESSFUL` with exit code 0.

- [ ] **Step 4: Commit**
  `git add . && git commit -m "chore: bootstrap multi-module Gradle project and design docs"`

---

### Task 2: Multi-Locale & Geometry Screen Classifier (`:core` — TDD)

**Files:**
- Create: `core/src/main/kotlin/com/dali951/instadmguard/core/UiNode.kt`
- Create: `core/src/main/kotlin/com/dali951/instadmguard/core/InstagramScreenClassifier.kt`
- Test: `core/src/test/kotlin/com/dali951/instadmguard/core/InstagramScreenClassifierTest.kt`

**Interfaces:**
- Produces:
  - `data class NodeBounds(val left: Int, val top: Int, val right: Int, val bottom: Int)`
  - `data class UiNode(val index: Int, val parentIndex: Int?, val viewId: String = "", val text: String = "", val contentDesc: String = "", val hintText: String = "", val className: String = "", val isClickable: Boolean = false, val isSelected: Boolean = false, val isFocused: Boolean = false, val isEditable: Boolean = false, val bounds: NodeBounds = NodeBounds(0, 0, 0, 0))`
  - `enum class InstagramScreenState { DM_INBOX, DM_THREAD, DM_AUXILIARY, REELS, SINGLE_POST, OUTSIDE_DM }`
  - `data class ScreenClassification(val state: InstagramScreenState, val dmButtonNodeIndex: Int? = null, val homeTabNodeIndex: Int? = null, val itemSignature: String? = null)`
  - `object InstagramScreenClassifier { fun classify(nodes: List<UiNode>, screenWidth: Int = 1080, screenHeight: Int = 2400): ScreenClassification }`

- [ ] **Step 1: Write failing unit tests in `InstagramScreenClassifierTest.kt`**
  Cover:
  1. `classifiesDmInboxByViewIdsAndFolderTabs` (`Primary`/`General`/`Requests` + FR `Principal`/`Général` + AR `الأساسية`/`العامة`)
  2. `classifiesDmThreadByMessageComposerInEnFrAr` (`"Message..."`, `"Votre message..."`, `"مراسلة..."`, `row_thread_composer`)
  3. `classifiesDmCallCameraThreadDetailsAndBrowserLiteAsDmAuxiliary` (`ig_call`, `direct_camera`, `direct_thread_detail`, `browser_lite`)
  4. `classifiesDirectSearchFocusedInputAsDmAuxiliary` *(Review Focus #1)*
  5. `prioritizesReelsOverMessageTextInsideReelCaption` *(Review Focus #2)*
  6. `detectsHomeFeedAndFindsClickableParentOfTopRightDmIcon` (both by `action_bar_inbox_button`/`"Direct"`/`"Messenger"`/`"unread message"` and top-right bounds fallback)
  7. `detectsExploreGridAndExtractsHomeTabBridgeIndex`
  8. `classifiesContextualSinglePostWhenNoFeedTabSelected` (`row_feed_photo` without selected `Home` tab -> `SINGLE_POST` with `itemSignature`)

- [ ] **Step 2: Run `:core:test` to verify RED failure**
  Run: `.\gradlew.bat :core:test -PcoreOnly=true --no-daemon`
  Expected: FAIL (unresolved references to `UiNode` / `InstagramScreenClassifier`).

- [ ] **Step 3: Implement `UiNode.kt` and `InstagramScreenClassifier.kt`**
  Evaluate priority order: `DM_AUXILIARY` -> `REELS` -> `DM_THREAD` -> `DM_INBOX` -> `SINGLE_POST` -> `OUTSIDE_DM`, resolving clickable ancestors via `parentIndex` for `dmButtonNodeIndex` and `homeTabNodeIndex`.

- [ ] **Step 4: Run `:core:test` to verify GREEN pass**
  Run: `.\gradlew.bat :core:test -PcoreOnly=true --no-daemon`
  Expected: `BUILD SUCCESSFUL`, all 8 classifier tests PASS.

- [ ] **Step 5: Commit**
  `git add core/ && git commit -m "feat(core): add multi-locale InstagramScreenClassifier with unit tests"`

---

### Task 3: Guard Decision Engine, Cooldown, & Single-Media Scroll Logic (`:core` — TDD)

**Files:**
- Create: `core/src/main/kotlin/com/dali951/instadmguard/core/GuardSettings.kt`
- Create: `core/src/main/kotlin/com/dali951/instadmguard/core/GuardDecisionEngine.kt`
- Test: `core/src/test/kotlin/com/dali951/instadmguard/core/GuardDecisionEngineTest.kt`

**Interfaces:**
- Consumes: `InstagramScreenState`, `ScreenClassification` from Task 2.
- Produces:
  - `data class GuardSettings(val masterEnabled: Boolean = true, val pauseUntilEpochMs: Long = 0L, val visualShieldEnabled: Boolean = true, val allowSingleDmMedia: Boolean = false, val impulseFrictionEnabled: Boolean = false, val onboardingCompleted: Boolean = false, val blockedCount: Int = 0)`
  - `enum class ScrollOrientation { NONE, HORIZONTAL, VERTICAL }`
  - `sealed interface GuardAction { data object AllowAndHideShield : GuardAction; data object HoldShieldCooldown : GuardAction; data class ClickNode(val nodeIndex: Int, val showShield: Boolean) : GuardAction; data class NavigateBack(val showShield: Boolean, val countAsBlock: Boolean) : GuardAction }`
  - `class GuardDecisionEngine(private val cooldownMs: Long = 400L)` with `fun evaluate(classification: ScreenClassification, settings: GuardSettings, nowMs: Long, isScrollEvent: Boolean = false, scrollOrientation: ScrollOrientation = ScrollOrientation.NONE): GuardAction` and `fun resetSession()`

- [ ] **Step 1: Write failing unit tests in `GuardDecisionEngineTest.kt`**
  Cover:
  1. `returnsAllowAndHideShieldWhenMasterDisabledOrPaused`
  2. `blocksReelsImmediatelyInStrictModeAndHonors400msCooldown`
  3. `suppressesDuplicateClicksWithin400msCooldownWhileKeepingShieldUp` *(Review Focus #3)*
  4. `bouncesBackIntoDmInboxWhenPressingBackFromInboxToHomeFeed` (verifies `DM_INBOX -> OUTSIDE_DM` clicks `dmButtonNodeIndex` instead of exiting)
  5. `usesHomeTabBridgeWhenOnExploreWithoutDmButton`
  6. `allowsSingleDmSharedReelFromDmThreadThenBlocksOnVerticalScrollOrSignatureChange`
  7. `allowsHorizontalCarouselSwipeButBlocksVerticalScrollOnSinglePost` *(Review Focus #4)*
  8. `doesNotGrantSingleMediaAllowanceFromThreadDetailsOrDmInbox`

- [ ] **Step 2: Run `:core:test` to verify RED failure**
  Run: `.\gradlew.bat :core:test -PcoreOnly=true --no-daemon`
  Expected: FAIL (unresolved `GuardSettings` / `GuardDecisionEngine`).

- [ ] **Step 3: Implement `GuardSettings.kt` and `GuardDecisionEngine.kt`**
  Track `lastActionMs`, `lastSafeState`, `lastSafeStateMs`, `activeSingleMediaSignature`, and `singleMediaEntryMs` (`2500L` ms entry window from `DM_THREAD`, `600L` ms settle window before vertical scroll triggers `NavigateBack`).

- [ ] **Step 4: Run `:core:test` to verify GREEN pass**
  Run: `.\gradlew.bat :core:test -PcoreOnly=true --no-daemon`
  Expected: `BUILD SUCCESSFUL`, all classifier + engine tests PASS.

- [ ] **Step 5: Commit**
  `git add core/ && git commit -m "feat(core): add stateful GuardDecisionEngine with cooldown and single-media rules"`

---

### Task 4: Semantic Version Comparator & Release Manifest Parser (`:core` — TDD)

**Files:**
- Create: `core/src/main/kotlin/com/dali951/instadmguard/core/VersionComparator.kt`
- Create: `core/src/main/kotlin/com/dali951/instadmguard/core/ReleaseAssetSelector.kt`
- Test: `core/src/test/kotlin/com/dali951/instadmguard/core/VersionComparatorTest.kt`

**Interfaces:**
- Produces:
  - `object VersionComparator { fun isRemoteVersionNewer(installedVersion: String, remoteTag: String): Boolean }`
  - `data class GithubAssetCandidate(val name: String, val downloadUrl: String)`
  - `object ReleaseAssetSelector { fun pickApkUrl(assets: List<GithubAssetCandidate>, fallbackUrl: String): String }`

- [ ] **Step 1: Write failing tests in `VersionComparatorTest.kt`**
  Cover:
  1. `comparesMultiDigitRunNumbersNumericallyNotLexicographically` (`"1.0.9"` vs `"v1.0.10"` -> `true`, `"1.0.12"` vs `"v1.0.12"` -> `false`, `"1.0.15"` vs `"v1.0.9"` -> `false`) *(Review Focus #5)*
  2. `handlesPreReleaseSuffixesAndLeadingVPrefix`
  3. `prefersExactInstaDmGuardApkOverVersionedApkAndFallsBackCleanly`

- [ ] **Step 2: Run `:core:test` to verify RED failure**
  Run: `.\gradlew.bat :core:test -PcoreOnly=true --no-daemon`
  Expected: FAIL.

- [ ] **Step 3: Implement `VersionComparator.kt` and `ReleaseAssetSelector.kt`**
  Strip leading `v`/`V` and `-suffix`, compare integer parts with zero-padding, and select `InstaDMGuard.apk` first among `.apk` assets.

- [ ] **Step 4: Run `:core:test` to verify GREEN pass**
  Run: `.\gradlew.bat :core:test -PcoreOnly=true --no-daemon`
  Expected: `BUILD SUCCESSFUL`, full `:core` suite green.

- [ ] **Step 5: Commit**
  `git add core/ && git commit -m "feat(core): add semantic VersionComparator and ReleaseAssetSelector"`

---

### Task 5: Android Guard Service, Black Shield, DataStore Repo, Pause Timer, & Updater (`:app`)

**Files:**
- Create: `app/src/main/res/xml/accessibility_service_config.xml`
- Create: `app/src/main/res/xml/file_paths.xml`
- Create: `app/src/main/res/values/strings.xml`, `app/src/main/res/drawable/ic_launcher_background.xml`, `app/src/main/res/drawable/ic_launcher_foreground.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`
- Create: `app/src/main/java/com/dali951/instadmguard/InstagramGuardApp.kt`
- Create: `app/src/main/java/com/dali951/instadmguard/GuardPreferencesRepository.kt`
- Create: `app/src/main/java/com/dali951/instadmguard/BlackShieldController.kt`
- Create: `app/src/main/java/com/dali951/instadmguard/InstagramGuardService.kt`
- Create: `app/src/main/java/com/dali951/instadmguard/PauseTimerService.kt`
- Create: `app/src/main/java/com/dali951/instadmguard/PauseAlarmReceiver.kt`
- Create: `app/src/main/java/com/dali951/instadmguard/PermissionHelper.kt`
- Create: `app/src/main/java/com/dali951/instadmguard/GitHubUpdater.kt`

**Interfaces:**
- Consumes: `UiNode`, `InstagramScreenClassifier`, `GuardSettings`, `GuardAction`, `GuardDecisionEngine`, `ScrollOrientation`, `VersionComparator`, `ReleaseAssetSelector` from `:core`.
- Produces:
  - `GuardPreferencesRepository` singleton (`settingsFlow: StateFlow<GuardSettings>`, `@Volatile var currentSnapshot: GuardSettings`, `setMasterEnabled`, `startFiveMinutePause`, `resumeGuardNow`, `setVisualShieldEnabled`, `setAllowSingleDmMedia`, `setImpulseFrictionEnabled`, `setOnboardingCompleted`, `incrementBlockedCount`).
  - `InstagramGuardService : AccessibilityService` wired to `accessibility_service_config.xml` and `BlackShieldController`.
  - `PauseTimerService : Service` + `PauseAlarmReceiver : BroadcastReceiver` managing the 5-minute countdown notification and exact/idle alarm wakeup.
  - `PermissionHelper` & `GitHubUpdater` targeting `https://api.github.com/repos/DALI951/insta-dm-guard/releases/latest`.

- [ ] **Step 1: Create XML resources and adaptive OLED launcher icons**
  Configure `accessibility_service_config.xml` (`packageNames="com.instagram.android"`, `typeWindowStateChanged|typeWindowContentChanged|typeViewScrolled`, `canRetrieveWindowContent="true"`, `flagReportViewIds|flagIncludeNotImportantViews`), `file_paths.xml`, `strings.xml`, and vector DM-shield icons.

- [ ] **Step 2: Implement `GuardPreferencesRepository.kt` and `InstagramGuardApp.kt`**
  Use a single `Context.dataStore` delegate (`insta_dm_guard_prefs`), initialize `StateFlow<GuardSettings>` on `Application.onCreate()`, and update `currentSnapshot` atomically on every preference mutation.

- [ ] **Step 3: Implement `BlackShieldController.kt` and `InstagramGuardService.kt`**
  Flatten `rootInActiveWindow` (cap 450 nodes / depth 28) into `List<UiNode>` while retaining `AccessibilityNodeInfo` references by index, detect horizontal vs vertical scroll deltas on `TYPE_VIEW_SCROLLED` (`event.scrollDeltaX` / `fromIndex` / class heuristics), execute `GuardDecisionEngine.evaluate(...)`, and manage the 400ms fail-safe `#000000` shield (`TYPE_APPLICATION_OVERLAY` if `Settings.canDrawOverlays` else `TYPE_ACCESSIBILITY_OVERLAY`).

- [ ] **Step 4: Implement `PauseTimerService.kt`, `PauseAlarmReceiver.kt`, `PermissionHelper.kt`, and `GitHubUpdater.kt`**
  Implement the 1-second ongoing pause notification with `"Resume Now"` action + `AlarmManager.setAndAllowWhileIdle` auto-resume, all 6 permission checks/intents (including `ACTION_APP_NOTIFICATION_SETTINGS` for `com.instagram.android`), and HTTP redirect-safe APK download + `FileProvider` install.

- [ ] **Step 5: Verify `:core:test` remains green and commit**
  Run: `.\gradlew.bat :core:test -PcoreOnly=true --no-daemon`
  Expected: `BUILD SUCCESSFUL`
  `git add app/ && git commit -m "feat(app): implement InstagramGuardService, black shield, pause timer, and updater"`

---

### Task 6: OLED Jetpack Compose Dashboard, 6-Step Setup Wizard, & Manifest (`:app`)

**Files:**
- Create: `app/src/main/java/com/dali951/instadmguard/ui/Theme.kt`
- Create: `app/src/main/java/com/dali951/instadmguard/ui/HoldToConfirmButton.kt`
- Create: `app/src/main/java/com/dali951/instadmguard/ui/OnboardingScreen.kt`
- Create: `app/src/main/java/com/dali951/instadmguard/ui/DashboardScreen.kt`
- Create: `app/src/main/java/com/dali951/instadmguard/MainActivity.kt`
- Create: `app/src/main/AndroidManifest.xml`
- Test: `app/src/test/java/com/dali951/instadmguard/AppConfigSanityTest.kt`

**Interfaces:**
- Consumes: `GuardPreferencesRepository`, `PermissionHelper`, `GitHubUpdater`, `PauseTimerService` from Task 5.
- Produces: Complete `MainActivity` + `AndroidManifest.xml` ready for `./gradlew assembleDebug` and `assembleRelease`.

- [ ] **Step 1: Implement `Theme.kt` and `HoldToConfirmButton.kt`**
  Pure `#000000` OLED surface palette and reusable button supporting instant click when `requireHold == false` and a 5000ms pointer-hold progress fill when `requireHold == true`.

- [ ] **Step 2: Implement `OnboardingScreen.kt` (6-Step First-Use Wizard)**
  Render live-updating cards for (1) Android 13+ Restricted Settings helper, (2) Accessibility Service, (3) Overlay Permission, (4) Unrestricted Battery, (5) Notifications & Install Unknown Apps, and (6) Instagram DM-Only Notification Channels, with `"Finish Setup"` persisting `onboardingCompleted = true`.

- [ ] **Step 3: Implement `DashboardScreen.kt`, `MainActivity.kt`, `AndroidManifest.xml`, and `AppConfigSanityTest.kt`**
  Wire `ON_RESUME` permission refresh, automatic launch `GitHubUpdater.checkLatestRelease(...)`, Service Status Card, Master Guard + 5-Minute Pause Countdown Card, Protection Rules Card, Instagram Notification Channels Card, and GitHub Updater Card. Declare all permissions (`SYSTEM_ALERT_WINDOW`, `POST_NOTIFICATIONS`, `REQUEST_INSTALL_PACKAGES`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `INTERNET`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`), `<queries><package android:name="com.instagram.android" /></queries>`, service, receiver, and `FileProvider` in `AndroidManifest.xml`.

- [ ] **Step 4: Verify `:core:test` passes and commit**
  Run: `.\gradlew.bat :core:test -PcoreOnly=true --no-daemon`
  Expected: `BUILD SUCCESSFUL`
  `git add app/ && git commit -m "feat(ui): build OLED Compose dashboard, 6-step setup wizard, and AndroidManifest"`

---

### Task 7: Release Keystore, GitHub Repo (`DALI951/insta-dm-guard`), & CI Release Pipeline

**Files:**
- Create: `.github/workflows/release.yml`
- Create: `README.md`

**Interfaces:**
- Consumes: Complete multi-module Android project from Tasks 1–6.
- Produces: Public GitHub repository `https://github.com/DALI951/insta-dm-guard`, configured repository signing secrets, green GitHub Actions run (`test`, `testDebugUnitTest`, `assembleDebug`, `assembleRelease`), published GitHub Release with `InstaDMGuard.apk`, and local copy at `dist/InstaDMGuard.apk`.

- [ ] **Step 1: Create `.github/workflows/release.yml` and `README.md`**
  Configure `ubuntu-latest` workflow with JDK 17 (`temurin`), `gradle/actions/setup-gradle@v4`, keystore decoding from `KEYSTORE_BASE64`, `./gradlew test testDebugUnitTest assembleDebug assembleRelease -PciVersionCode=$((100 + GITHUB_RUN_NUMBER)) -PciVersionName=1.0.${{ github.run_number }} --no-daemon`, artifact upload, and `gh release create "v1.0.${{ github.run_number }}" InstaDMGuard.apk "InstaDMGuard-v1.0.${{ github.run_number }}.apk" --latest`.

- [ ] **Step 2: Generate RSA-2048 release keystore via JDK 17 `keytool`**
  Generate `.keystore/release.jks` (gitignored) with `C:\Program Files\Eclipse Adoptium\jdk-17.0.20.8-hotspot\bin\keytool.exe` and verify `keytool -list` succeeds.

- [ ] **Step 3: Create `DALI951/insta-dm-guard` on GitHub, configure signing secrets, and push `main`**
  Commit `.github/workflows/release.yml` and `README.md`, create public repo via `gh repo create DALI951/insta-dm-guard --public --source=. --remote=origin`, set `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` via `gh secret set`, and push `main`.

- [ ] **Step 4: Watch GitHub Actions build & verify GitHub Release APK**
  Run `gh run watch --exit-status`, verify `gh release view --json tagName,assets` shows `InstaDMGuard.apk` published on GitHub Releases, and download `InstaDMGuard.apk` into `dist/InstaDMGuard.apk`.
