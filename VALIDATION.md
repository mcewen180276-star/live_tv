# V1.1 validation (19 December 2026)
- Pure Java parser tests passed, including quoted M3U metadata, HLS manifest handling, duplicate grouping, quality extraction, plain URL lists, PLS, personal RTSP, unsafe-scheme/credential rejection, and HTML response rejection.
- All application Java source compiled with Java 17 language compatibility against Android API 35 android.jar and Media3 1.4.1 class jars.
- Android XML resources and manifest parsed successfully, including the new adaptive icon resources.
- GitHub Actions YAML parsed; setup-android now uses v4 with only platform-tools, rather than the old v3 default obsolete tools package.
- A broad Radio Browser test returned 100 listings; the initial SepiaSearch test returned a live listing. These are network response tests, not verified playable feeds.
- Application ID remains com.mike.mylivetv; versionCode increased to 2 and versionName is 1.1. The included personal signing key matches V1 byte-for-byte (SHA-256 checked).
- Full Gradle APK packaging and device UI/playback are not tested in this workspace. GitHub Actions will perform the full APK build. The search is limited to configured catalogues/indexes and ordinary provider web searches: it cannot find every internet stream.
