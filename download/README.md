# Neon Chat APK Download

Latest built Android APK (`v2.3`): [`neon-chat-latest.apk`](./neon-chat-latest.apk)

[![Download Neon Chat APK](https://img.shields.io/badge/Download-Neon%20Chat%20APK-1E88E5?style=for-the-badge&logo=android&logoColor=white)](./neon-chat-latest.apk)

## Direct Raw GitHub Download Link

Replace `<owner>`, `<repo>`, and `<branch>` (usually `main`) with your repository details:

```text
https://raw.githubusercontent.com/<owner>/<repo>/<branch>/download/neon-chat-latest.apk
```

## Notes
- Only the latest APK is kept inside `download/` — outdated builds are replaced automatically on every update.
- Built with `./gradlew :app:assembleDebug` (JDK 21 / Gradle).
- Pushing new app updates to `main` automatically triggers [`.github/workflows/build-apk.yml`](../.github/workflows/build-apk.yml) to rebuild and commit the updated APK here.
