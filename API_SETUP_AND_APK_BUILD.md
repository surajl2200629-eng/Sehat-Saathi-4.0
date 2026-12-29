# APK Build, Permissions & Device Testing Checklist

## Option A: Bina Android Studio ke APK Banayein (GitHub Actions — Recommended)
1. Download ki gayi ZIP extract karein aur apne ek naye GitHub repo mein upload/push karein.
2. GitHub repo mein **Actions** tab kholein -> **Build Sehat Saathi APK** -> **Run workflow**.
3. ~3–4 minute mein build complete hoga. Uske andar **Artifacts -> SehatSaathi-debug-apk** download karke ZIP unzip karein — usme aapko install karne layak `app-debug.apk` mil jayega.
4. Phone par APK install karte waqt *"Install unknown apps"* allow karein.

## Option B: Local Android Studio se APK Banayein
From the project root in Terminal (JDK 17 required):
```bash
./gradlew assembleDebug
```
APK output path:
`app/build/outputs/apk/debug/app-debug.apk`

## 2. Samsung Health -> Health Connect Setup
1. Install **Samsung Health** from Galaxy Store / Play Store.
2. Open **Samsung Health** -> Settings -> **Health Connect** -> Turn ON sync.
3. Open **Sehat Saathi** -> Tap **Health Permissions** -> Grant Steps, Distance, Calories, Exercise, Sleep, Heart Rate.
4. Tap **Sync Now**. WorkManager will then run automatic background sync every hour.

## 3. Features Requiring Physical Android Device Testing
- Real Android Health Connect permission dialog & Samsung Health record sync
- WorkManager hourly background execution under Android battery optimization
- Hardware GPS route recording during outdoor runs
- Native Android `SpeechRecognizer` (`hi-IN`) & `TextToSpeech` offline packs
