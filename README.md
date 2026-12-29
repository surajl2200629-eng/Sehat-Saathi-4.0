# Sehat Saathi — Android Studio Project (Kotlin + Jetpack Compose)

Owner: **Suraj Chauhan**  
Language: **Hinglish / Hindi / English**  
Theme: **Green, Black & White (Dark + Light Mode)**

## Architecture Overview
- **Health Sync**: Android Health Connect (`androidx.health.connect:connect-client`) reading authorized records from compatible apps including **Samsung Health**.
- **Offline Storage**: Room Database (`SehatSaathiDatabase`) with deterministic primary-key deduplication + offline pending sync queue.
- **Background Sync**: WorkManager (`HealthSyncWorker`) periodic sync with network constraints and exponential backoff.
- **Voice AI**: Android `SpeechRecognizer` (`hi-IN` / `en-IN`) + `TextToSpeech`.
- **Secure Cloud Backend**: Zero API keys inside the APK. All Gemini / optional OpenAI requests go through your deployed HTTPS cloud backend (`BuildConfig.BACKEND_BASE_URL`).

## Quick Start in Android Studio
1. Extract the downloaded ZIP into a local folder (e.g. `C:\AndroidProjects\SehatSaathi`).
2. Open **Android Studio Ladybug / Meerkat (2024.2+)** -> **Open** -> select the folder.
3. Add your deployed cloud backend URL in `local.properties`:
   ```properties
   BACKEND_BASE_URL=https://your-cloud-run-service-url.run.app
   ```
4. Let Gradle Sync finish (JDK 17 recommended).
5. Install **Health Connect** (built-in on Android 14+, Play Store app on Android 9–13).
6. Connect **Samsung Health** -> Settings -> Health Connect -> Allow Sehat Saathi permissions.
7. Run on a real Android device or build APK: **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.

See `docs/API_SETUP_AND_APK_BUILD.md` and `backend/README_CLOUD_DEPLOY.md` for full setup.
