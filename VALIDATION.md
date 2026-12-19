# V1 validation (19 December 2026)
- Pure Java playlist test suite passed (quoted metadata, HLS manifest detection, relative links, duplicate grouping, URL checks, query filter, HLS quality detection).
- All application Java source compiled with Java 17 language compatibility against Android API 35 android.jar and Media3 1.4.1 library class jars.
- All Android resource/manifest XML parsed successfully.
- Teleonline and TDTChannels playlist URLs returned M3U documents with 580 and 575 HTTP(S) lines respectively at the time of checking. The two counts may overlap and are not counts of verified working channels.
- Radio Browser returned 3 matches for a limited BBC test. SepiaSearch returned a live listing for a test query.
- Full Gradle APK assembly and on-device playback/UI/EPG are not tested in this workspace. The workflow will assemble the APK and run the parser tests on GitHub Actions.
