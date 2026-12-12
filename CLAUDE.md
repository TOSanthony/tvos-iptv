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
- New hosts: the app talks only to the person's own provider (and the logo addresses its list gives), for
  updates GitHub's releases of this repository (`Updates`) and, with the person's own free key (Réglages > Clé TMDB, `Prefs` "tmdb",
  never in the repository, the APK or a log), TMDB: `api.tmdb.org` and `image.tmdb.org` (`Tmdb`: poster and summary of a film or
  series the list gives none for; one search per title, kept 30 days in `DiskCache`). Nothing else.
- Updates (`Updates`, `UpdateReceiver`): at app start (every 6 h) and from Réglages, the latest release is read; the
  APK is downloaded only from this repository's releases, checked against GitHub's size and SHA-256, must be newer and
  signed with the release key, then Android's installer asks. `RELEASE_CERT` is empty in the source: the CI writes the
  key's SHA-256 into it when the secrets exist, so only that APK takes releases. Keep the asset named `TvosIPTV.apk`,
  `versionName` rising (the CI's run number) and the same signing key.

- Sound: Media3 1.9.0 with the Jellyfin FFmpeg decoder (`org.jellyfin.media3:media3-ffmpeg-decoder:1.9.0+1`, GPLv3,
  versions follow Media3's; compileSdk 35). `EXTENSION_RENDERER_MODE_PREFER` makes FFmpeg decode Dolby/DTS/TrueHD: the box's
  own AC3 decoder left the system volume without effect (the TV answered "use IR control"), and TrueHD/DTS had no sound.
  PCM-only sink (never passthrough; the old Réglages row "Son Dolby / DTS direct" is gone, and it had been writing over the Xtream password, which shares the "pass" key), 5.1/7.1 mixed to stereo. The app never handles
  the volume keys: on TVs the window manager takes them before the app. Tested on the person's box (Roi Lion AC3, Fury).

## Layout

- `MainActivity` shows `LoginScreen` (first run, or "Changer de playlist") or `HomeScreen` (tabs Accueil, TV, Films, Séries,
  Rechercher, Réglages). Each tab is a `Pane`: `HomePane` (Accueil: "Reprendre la lecture", a row of `PosterCard` with a progress bar for the
  films and series being watched, then "Chaînes récentes", then "Ajoutés récemment" (`Library.recent`: the films and series with the newest `added` date, which only Xtream gives: `added` for films, `last_modified` for series; none for an M3U list, and 0 until the list is read again after the update to database version 2; the page scrolls in a `ScrollView`); fed by `History`, small JSON lists in the private preferences: `PlayerActivity` records
  a live channel at `play` and a film or the series (`Library.detail`) with its episode and position in `saveNow`; a film seen to the end
  leaves; OK plays a film from where it stopped, opens a series' page, plays a channel zapping in its group; `MainActivity.onStart` calls
  `HomeScreen.refreshHome`), `LiveScreen` (group chips + 5-column grid of `ChannelCard`), `VodPane` (Films and
  Séries, as tvOS's library: `CategoryView` list on the left, 5-column grid of `PosterCard` on the right; OK on a tab, or Down, goes
  into the list, the category under the focus is shown at once, OK goes to the grid, OK on a poster opens `DetailActivity`; Back goes grid → list → tabs;
  `Pane.enter()` / `Pane.topEdge()` do the tab ↔ pane focus); the list starts with "Tout" (every title of the shown groups, `Library.all`, not kept in memory) and a round `SortButton` above the grid flips between the playlist's order and the newest added first (`Library.items(kind, group, sort)`, kept per tab in `Prefs` "vodsort"+kind), `SearchPane` (Rechercher, tvOS-style: `QueryView` text, a row of `KeyView` keys (123 switches to digits, also Play/Pause), then films and series (never TV, never the groups switched off)
  whose name has every word typed, searched off the UI thread), `SettingsScreen` (theme, stream format, groups shown per tab: TV, Films, Séries (`Prefs.hidden(kind)`), update, change playlist).
- `PlayerActivity` plays a live channel (Up/Down zap in the list it was opened from, OK shows the banner), a movie or
  an episode (Left/Right jump 10 s, held 30 s, OK pauses, starts where the person stopped, goes on to the next episode).
  Where they stopped is `Resume`, in the private preferences under a hash of the address (0 none, -1 seen). Its controls
  are tvOS's (`ZapOverlay`): Up (Menu on a live channel) puts the focus on the round buttons, audio and subtitles; OK opens
  their popup of choices (`PlayerActivity.openPopup`, Media3 track overrides); subtitles are drawn by `ZapOverlay` from
  `onCues` (text only, no bitmap subtitles).
- `DetailActivity`: a movie's page (Lecture / Reprendre / Depuis le début) or a series' (seasons, episodes). Xtream gives
  the summary and episodes at open time (`get_vod_info`, `get_series_info`, off the UI thread through `Library.background`);
  an M3U list's episodes are gathered by series from names like "Show S01E02" (`Library.set`, `Library.episodes`).
- Data: `Source` (what the person signed in with) → `Library.refresh` → `M3u` or `Xtream` → SQLite (`Db`, `library.db`: table `item`
  with kind, group, position, name, lower-case name, logo, address, EPG id, summary, one-line info, added date; table `episode` for the episodes
  of M3U series). `Channel.kind`: 0 live, 1 movie, 2 series. At start (`Library.load`, off the UI thread) only the live channels and
  the groups' names are read; a group of films or series is read when shown (`Library.items`, last 8 groups kept in memory, `cachedItems`
  for the UI thread), the search is `Library.search` (`instr` on the lower-case name). The summary, year/genre/rating line
  (`Xtream.meta`) that `get_series` and `get_vod_streams` already carry are kept with each title (`Channel.plot`, `Channel.info`) and
  shown on the page before the server answers. An old `channels.tsv` is imported once, then deleted. An Xtream series is stored as
  address `series:<id>`; its episodes come at open time (`Http.cached`, 7 days); an M3U series' episodes are in `episode`
  (`Library.episodesOf`). A server without films or series, or failing there, still gives its channels.
  A group hidden in Réglages: TV drops it in `Library.readLive`; Films and Séries list it in Réglages (`Library.groupNames(kind)`)
  and `VodPane` leaves it out (`Prefs.hidden(kind)`). `Library.version` goes up when the playlist is read again.

- Sounds: `Click` is Free My TV's launcher click (a synthesized "tock" in a SoundPool, on its own thread): `HomeScreen` plays
  it when the focus moves and on OK; never in the player. Réglages "Sons de navigation" (`sounds`, on by default).

- Speed: the saved playlist is read off the UI thread (`Library.ready`, "Chargement…" until `MainActivity` can build the home screen);
  never open `Db` or call `Library.items` / `search` / `episodesOf` on the UI thread.
  `Images` keeps on the TV a light copy (at most 400x600, JPEG or PNG when transparent), brings the memory copy down to the card's
  size, decodes on background-priority threads, and `warm` fetches the two rows below a grid's first poster one at a time after
  what is on screen. Grid cards set their listeners once (`onCreateViewHolder`), not at every bind. 

- Fewer requests to the provider (bans): `DiskCache` keeps pictures (`Images`, 150 MB, oldest out, a failed one is not asked again for a day)
  and film/series pages (`Http.cached`, 7 days, the old copy is used when the server fails) in the app's cache folder, named by a
  hash of the address (never the address: it holds the password). The playlist itself is in `library.db`, refreshed only on request.

## Next steps (the person's plan)

1. Done in the first push: sign-in, tabs, live groups and channels, player, light/dark, Settings.
2. Done (not tried yet): Films and Séries tabs: rows, detail page, resume playback. Still to do there: a hero banner,
   "recently added" row.
3. EPG (XMLTV): first part done (not tried yet): Réglages "Guide TV (EPG)" (off by default, Xtream only) downloads the account's `xmltv.php` (the provider's own host), keeps the next 24 h for the list's channels in table `epg` (`Epg`, off the UI thread), shows the programme on now under each `ChannelCard` (`ChannelCard.T` is 78 with the guide on, else 46) and now/next in the live banner. Still to do: a full guide grid.
4. Search with tvOS's keyboard: done and approved by the person on their TV (`SearchPane`, `KeyView`, `QueryView`, `TipView`: keep it
   as it is, the sizes come from their tvOS screenshot). Still to do: profiles, favourites, recent searches.
