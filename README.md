# Neon Chat

Native Android AI companion built with Kotlin, Jetpack Compose, Material 3, Firebase AI Logic + App Check, CameraX Smart Square Lens, local session persistence, and tap-to-speak voice output.

## Direct APK Download

[![Download Neon Chat APK](https://img.shields.io/badge/Download-Neon%20Chat%20APK-1E88E5?style=for-the-badge&logo=android&logoColor=white)](./download/neon-chat-latest.apk)

Direct raw GitHub link (replace `<owner>`, `<repo>`, and `<branch>`):

```text
https://raw.githubusercontent.com/<owner>/<repo>/<branch>/download/neon-chat-latest.apk
```

## Current Version (`2.3`) Highlights
- **Strict Admin Lock (`ayazbugti100@gmail.com`)**: Only the verified Google account `ayazbugti100@gmail.com` can view or operate the Admin Control panel and read real user quotas/feedback in Cloud Firestore.
- **Real Gmail Sync Only (Zero Dummy Users) & Red Alerts**: Only real Google Sign-In accounts (`name`, `email`, `photoUrl`) are stored in `/users/{userId}` and shown in Live Accounts with a **Refresh Live** button. Admin limit changes sync immediately, and exhausted (`LIMIT OVER`) or `BLOCKED` accounts highlight in red.
- **Live Like / Dislike Feedback Feed**: Tapping Like or Dislike on any AI message sends a live feedback record to Firestore `/feedback`, streamed in real time to `ayazbugti100@gmail.com` inside the Admin panel.
- **Real App Check Token Check & Debug Token Helper**: Both `Usage and limits` and `Admin Control` include a live **Check / Refresh Token** button reporting genuine Firebase App Check attestation status.
- **Intelligent AI Brain & Request Classification**: Routes text chat, voice conversation, image generation, image editing, web search, general knowledge, translation, coding, and video-related questions accurately (answering live-video questions without triggering live video).
- **Strict Language Lock**: Enforces Hindi, Urdu, English, and Arabic locks without mixing scripts or reverting to another language until explicitly switched.
- **Voice Confidence Check**: Checks speech recognition confidence and asks the user to repeat when unclear rather than guessing.
- **Photorealistic Single-Image Generation & Follow-Up Edits**: Preserves subject, clothing, background, and realistic style (no auto-cartoon or split-screen outputs), resolves follow-up edit instructions against the most recent image in the current session, and keeps cleared chats isolated.
- **Duplicate Request Prevention & Response Validation**: Blocks duplicate taps while generating, validates replies before displaying them, and shows honest offline messages when explicit web search cannot run.
- **No External Database Required**: Does not use Firestore, Supabase, or Google Sign-In as a requirement for chat or image generation.
- **Tap-to-Speak TTS Only**: Auto-Speak is off by default; replies speak only when the speaker button is tapped.

## Automated Build & Sync (GitHub Actions)
Pushing changes to `app/**`, `gradle/**`, `build.gradle.kts`, or `settings.gradle.kts` on `main` automatically rebuilds and replaces [`download/neon-chat-latest.apk`](./download/neon-chat-latest.apk) via [`.github/workflows/build-apk.yml`](./.github/workflows/build-apk.yml).
You can also trigger a manual build anytime from **Actions → Build Neon Chat APK → Run workflow**.
