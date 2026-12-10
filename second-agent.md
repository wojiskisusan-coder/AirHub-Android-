# If you are the first agent, read this after switching

## Summary of Completed Features & Fixes
1. **Restored Native Chrome Trusted Web Activity (TWA) & Removed Self-Contained WebView**:
   - Deleted the isolated WebView (`AirHubWebAppScreen.kt`) and `FirebaseWebSessionBridge.kt` so AirHub opens directly in the user's device Chrome browser (`com.android.chrome`) where existing Google accounts, passkeys, and WebRTC work natively without re-entering credentials or triggering `400 Bad Request` OAuth errors.
   - Enhanced `TwaLauncherHelper.kt` with startup `warmUpAndValidate(context)` (pre-warms Chrome and runs `validateRelationship(RELATION_HANDLE_ALL_URLS)` + `mayLaunchUrl`), system light/dark color scheme matching, `TrustedWebActivityDisplayMode.DefaultMode()`, live `TwaVerificationInfo` tracking, and a 1-tap **Copy assetlinks** helper in Developer Mode.
   - Removed WebView-only `CAMERA` / `RECORD_AUDIO` / `MODIFY_AUDIO_SETTINGS` permissions from `AndroidManifest.xml` (Chrome handles media permissions natively in TWA).
2. **Kept Telegram Doodle Background, Zoomed-Out Icons & Beginner UX**:
   - Kept `TelegramDoodleBackdrop` & `TelegramCallStageBackdrop` (`telegram_doodle_pattern.png` from `airhub-ai-studio/src/assets/pattern.svg`), zoomed-out launcher/notification/sign-in icons, once-only `PermissionOnboardingModal`, beginner Home UI, and Developer Mode console (`CompanionDashboardScreen.kt`).
3. **Updated APK Deliverable**:
   - Rebuilt `apk-here/airhub-lite-debug.apk`.

## Important Domain Verification Note for Fullscreen TWA (No URL Bar)
- On `https://air-hub-chats.vercel.app/.well-known/assetlinks.json`, Chrome currently sees only fingerprint `6F:78:3F:49:...`.
- For Chrome to hide the domain address bar completely on builds signed by this workspace's `debug.keystore`, `public/.well-known/assetlinks.json` in the Vercel web repo must include this workspace's SHA-256:
  `60:A0:06:48:A8:2D:1F:AB:44:5C:83:6B:A1:96:72:0D:DA:42:47:24:6B:47:50:7E:DA:C8:F6:6D:21:28:64:4E`
  (also copyable directly inside Developer Mode in the app via **Copy assetlinks**).
