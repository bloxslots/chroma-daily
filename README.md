# Chroma Daily

See a color for 3 seconds. Rebuild it from memory with hue, saturation and brightness sliders. Five colors a day, the same for everyone. Then share your score.

```
Chroma Daily #3 🎨 41.7/50
🟩🟩🟨🟩🟧
🔥 4 day streak
Can you beat me? https://play.google.com/store/apps/details?id=com.chromadaily.app
```

## Why it can spread

- **One shared puzzle a day.** Everyone plays the same five colors, so scores are directly comparable ("I got 43, you?").
- **A score you can share without spoilers.** The emoji grid shows how you did without giving away the colors, and every share carries the store link.
- **Short and scarce.** About 60 seconds a day, with no way to replay the daily, so people come back tomorrow.
- **Streaks** give players a reason to come back every day.
- **Practice mode** gives unlimited play for people who get hooked.
- **Scoring by human vision.** Scores use CIELAB ΔE, so they match how different two colors look to people rather than raw RGB numbers. Near-misses feel fair.

## Get the APK (no Android Studio needed)

1. Create a new GitHub repository and push this folder to it.
2. Open the **Actions** tab. The **Build APK** workflow runs on every push (about 3–4 minutes).
3. Open the finished run and download **ChromaDaily-debug-apk**. Unzip it to get `app-debug.apk`.
4. Copy it to your Android phone and open it. Allow "install unknown apps" when asked.

## Or build locally

Install Android Studio (or the Android SDK command-line tools with JDK 17), then:

```
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## Publishing to Google Play

Play needs a **signed release bundle (.aab)**, not the debug APK.

1. Create an upload key once and keep it safe. If you lose it you'll have to go through Google's key-reset process.
   `keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias chroma`
2. In the GitHub repository, go to Settings → Secrets → Actions and add:
   `CHROMA_KEYSTORE_B64` (output of `base64 -w0 release.jks`), `CHROMA_KEYSTORE_PASSWORD`, `CHROMA_KEY_ALIAS`, `CHROMA_KEY_PASSWORD`.
3. Push. Download **ChromaDaily-release-aab** from the run and upload it in the Play Console.
4. Before launch, change `applicationId` in `app/build.gradle` and `STORE_LINK` in `MainActivity.java` if you choose a different package name. The app ID can never change after you publish.

Play Console checklist: $25 developer account; a privacy policy URL (the app collects no data and has no internet permission, so this is short); the Data safety form ("no data collected"); content rating questionnaire; 512×512 icon, 1024×500 feature graphic and at least 2 phone screenshots. New personal developer accounts must run a **closed test with at least 12 testers for 14 days** before going to production.

## Project layout

- `ColorMath.java`: daily seeded colors, HSB↔RGB conversion, CIELAB ΔE scoring, emoji and remarks (pure Java, no Android code)
- `MainActivity.java`: all screens, built in code with framework widgets; streaks stored in SharedPreferences
- No third-party libraries, no internet permission, no ads, no tracking. The APK is roughly 40 KB.

## Growth ideas for v1.1

- Shareable result image (target vs. guess tiles) in addition to the text, for Instagram and TikTok stories
- Daily reminder notification ("Today's colors are ready")
- Friends leaderboard (needs a backend)
- "Hard mode": 1.5 seconds to memorize, no saturation slider hints
