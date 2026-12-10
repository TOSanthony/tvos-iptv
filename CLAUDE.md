# tvOS IPTV: notes for Claude

An Android TV / Google TV app that plays IPTV (Xtream Codes account or M3U/M3U8 list) with a tvOS look: tab capsule,
rows and grids of cards that lift when focused, light and dark themes, a Settings list. Java 17 language level, Gradle,
Media3 (ExoPlayer, HLS) and RecyclerView only. Package `io.tvosiptv`, sources in `app/src/main/java/io/tvosiptv`.
Sister project: TOSanthony/free-my-tv (the tvOS-style home screen); its measurements and habits apply here.

## Always

- The person is French-speaking, not necessarily technical: answer in French, short and friendly.
- Nothing can be compiled or tried in the cloud session (no Android SDK, Maven is blocked). Say so after every change:
  the person's CI (`.github/workflows/release.yml`, JDK 17, Gradle 8.9, AGP 8.5.2, compileSdk 34) compiles, and they
  paste the errors back. A `javac` pass without the SDK only finds syntax errors (every "cannot find symbol" is the
  missing SDK).
- Never commit keystores, passwords, provider addresses, usernames or playlists. Credentials live only in the app's
  private preferences on the TV. Never log or show an address that holds them (`Http`, `Library.why`).
- The app carries no channel list, no provider and no account: it plays what the person's own subscription gives.
- Sizes are written for 1920×1080 and scaled with `Ui.px` / `Ui.pf` (`Ui.k`). Colors come from `Look`, so light and dark
  stay in step. No allocations in `onDraw`; no network or disk on the UI thread (`Library`, `Images` do it off it).
- Text is French, written directly in the code.
- New hosts: the app talks only to the person's own provider (and the logo addresses its list gives) and, for
  updates, GitHub's releases of this repository (`Updates`). Nothing else.
- Updates (`Updates`, `UpdateReceiver`): at app start (every 6 h) and from Réglages, the latest release is read; the
  APK is downloaded only from this repository's releases, checked against GitHub's size and SHA-256, must be newer and
  signed with the release key, then Android's installer asks. `RELEASE_CERT` is empty in the source: the CI writes the
  key's SHA-256 into it when the secrets exist, so only that APK takes releases. Keep the asset named `TvosIPTV.apk`,
  `versionName` rising (the CI's run number) and the same signing key.

## Layout

- `MainActivity` shows `LoginScreen` (first run, or "Changer de playlist") or `HomeScreen` (tabs TV, Films, Séries,
  Réglages). Each tab is a `Pane`: `LiveScreen` (group chips + 5-column grid of `ChannelCard`), `NoticePane` (Films and
  Séries until step 2), `SettingsScreen` (theme, stream format, groups shown, update, change playlist).
- `PlayerActivity` plays a live channel (Up/Down zap in the list it was opened from, OK shows the banner).
- Data: `Source` (what the person signed in with) → `Library.refresh` → `M3u` or `Xtream` → `channels.tsv` in the app's
  files, read again at start (`Library.load`). `Channel.kind`: 0 live, 1 movie, 2 series.

## Next steps (the person's plan)

1. Done in the first push: sign-in, tabs, live groups and channels, player, light/dark, Settings.
2. Films and Séries tabs: rows, detail page, resume playback (Xtream `get_vod_*` / `get_series*`, M3U `/movie/` `/series/`).
3. EPG (XMLTV): the programme on now and next on each channel, the banner and a guide.
4. Settings and search: profiles, on-screen keyboard like tvOS's, favourites.
