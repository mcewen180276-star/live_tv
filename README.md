# My Live TV – V1.1
Native Android source project (Android 8.0+, compile/target SDK 35). Built for phone and tablet. No casting component, subscription, account, or paid API inside the app.

## What's new in V1.1
- Distinct purple/orange adaptive TV launcher icon.
- Build workflow uses setup-android v4 and explicit platform-tools, avoiding the obsolete tools package failure.
- Deep search (on by default): pages through more public creator and radio results; includes public creator links where rights or current availability cannot be independently verified and radio listings reported offline. Standard mode retains the narrower search. Creator links open the host's normal player; no protected-media extraction.
- Clear untested, responding, unavailable and unconfirmed filters. A group has individual source check labels; verified/responding alternatives are tried first. More → Check up to 15 visible / next results performs a limited background HTTP check. These status labels are session-only and do not certify streaming rights or permanent availability.
- M3U, PLS and plain HTTP(S) URL list imports. Personal RTSP links without embedded credentials and supported uncommon containers (FLV, MPEG-TS, etc.) can be tried. Hold a channel to open a direct URL in an installed external media player.
- Web search offers public live stream, official broadcaster and YouTube search options. Searches open the corresponding site's normal results pages.

## Build on GitHub
1. Unzip everything into a **private** GitHub repository, with the files at its root. Include hidden `.github` and `.gitignore`.
2. Open **Actions → Build My Live TV → Run workflow** (or push to main/master).
3. Download the **MyLiveTV-V1.1** artifact when the job is green, unzip it and install app-debug.apk on Android.
4. Future personal builds must retain application ID `com.mike.mylivetv`, signing key and increasing versionCode. Keep a private backup of the signing key. Do not publish it.

The included keystore is a unique personal development key for easy in-place upgrades in your private repo. Its password is deliberately present in this source workflow. For production/public repositories, create your own private release key before installing the first build, store it as GitHub secrets (`MYLIVETV_KEYSTORE_BASE64`, `MYLIVETV_STORE_PASSWORD`, `MYLIVETV_KEY_ALIAS`, `MYLIVETV_KEY_PASSWORD`), and never commit a private key. Switching keys after installing requires reinstalling and can lose data; retain the same key for subsequent builds. The provided workflow creates a debuggable APK for personal use, not a Play Store release.

## Using the app
- First start shows official UK/world provider pages immediately and automatically downloads two live TV catalogues; results are cached internally. When you reopen after 24 hours the app tries to refresh, and Sources → Refresh online directories forces an update. No scheduled background refresh while the app is closed.
- Type in Search for instant local filtering. **Deep search** additionally queries Radio Browser (up to 200 listings) and the public PeerTube live index (up to 150 listings); it refreshes the TV catalogues when stale. **Web search** uses your normal internet browser to search for more legitimate live sources. No unrestricted web crawler or generic search API is included; there is no guarantee of finding every stream. PeerTube results link to public creator pages, not extracted streams; licence/rights status is labelled and an isLive flag does not mean the stream is on air now. Use only sources you have permission to access.
- Direct HLS, MPEG-DASH, personal RTSP and supported progressive media are handled by Media3. Official services and video platform pages open externally. Choose the quality cap or full-screen; playback pauses when you leave the app.
- Hold a channel to see alternate sources, check availability (up to five), copy its URL, open it in a browser, send a direct link to an external player, or favourite it. Exact duplicate URLs are removed; sources with the same guide ID (or matching conservative metadata when no ID is present) are grouped. On a player error, direct alternatives in the group are attempted. HTTP reachability is not the same as successful playback; quality is reported when manifest or decoder provides it.
- Use Sources to add an authorised M3U/M3U8/PLS URL, import a local M3U/PLS/plain URL list or save a direct stream/page. These and favourites/history survive normal restarts. Use the **My sources** filter to see imported items.
- TV guide can download XMLTV (including gzip) and shows now/next when a channel's tvg-id matches. Default uses TDTChannels; choose a different authorised EPG URL for own sources. Current guide is in-session and is not refreshed automatically.
- Search terms and requested playlist URLs are sent to the selected providers on network requests; the app doesn't send an analytics identifier. Unencrypted HTTP is supported for legacy sources; prefer HTTPS. No external storage permission is required. Imported URLs are stored in private app data, not exported. Uninstalling clears app data.
- Update menu opens the GitHub release page you configure; it is not a self-updater.

## Sources & credits
- Teleonline – author describes the directory as official and authorised: https://github.com/teleonline/listas/blob/main/README.en.md; catalogue https://teleonline.github.io/listas/tv.m3u8
- TDTChannels – official/authorised open channels with focus on Spain: https://www.tdtchannels.com/listas/; catalogue https://www.tdtchannels.com/lists/tv_mpd.m3u8
- Radio Browser public API: https://docs.radio-browser.info/
- PeerTube/SepiaSearch discovery: https://docs.joinpeertube.org/use/search
- AndroidX Media3: https://developer.android.com/media/media3/exoplayer/hello-world
- Official provider pages are links, not bundled video content. Streams are not rehosted, proxy-transmitted, or extracted from protected players. Providers may enforce geographic restrictions, accounts, DRM, advertising and TV licensing. Use only content you are authorised to watch.

## Testing
`bash tests/run.sh` compiles and runs the pure Java playlist parsing/grouping/quality and search tests. CI runs these before assembling the APK. The catalogues and search endpoints depend on outside providers and may change.
