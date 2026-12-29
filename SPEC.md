# Etona — Technical Specification

## 1. Overview & Target Hardware
**Etona** is a lightweight, ad-free, zero-GMS native Android IPTV app for elderly/family use, shipping Touch (phone/tablet) and TV Box (D-pad) UIs in a single APK.

- **App Name:** Etona | **Application ID:** `app.etona` | **Code namespace:** `com.orderafk.sadetv` (from the former name, kept on purpose)
- **SDK:** `minSdk = 26`, `targetSdk = 35`, `compileSdk = 37.2` (only the APIs to build against; the libraries require it)
- **Primary Devices:**
  1. **Huawei MatePad T8:** Android 10 (API 29), EMUI 10, no GMS, no GPS, MT8768, **2 GB RAM**, 800×1280.
  2. **Next Start Pro 4K (2nd Gen):** Android 12 Google TV (API 31), RTD1325, **2 GB RAM**, Google G10 remote (D-Pad, OK, Back, Volume — no number pad or dedicated CH +/-).
- **Permissions (Strict):** Only `INTERNET` and `ACCESS_NETWORK_STATE`. No GMS, Firebase, location, storage, camera, or mic permissions.

## 2. Tech Stack & Architecture
- **UI:** Kotlin, Jetpack Compose (Material 3) + Compose for TV (`androidx.tv:tv-material`).
- **Player:** AndroidX Media3 (`media3-exoplayer`, `media3-exoplayer-hls`, `media3-datasource-okhttp`, `media3-ui`). No WebView or external browser.
- **Data:** OkHttp, Kotlinx Serialization, Room (EPG cache), DataStore Preferences (settings, favorites, last watched channel, picture shape), Coil 3 (channel logos).
- **Structure:** Single-module clean MVVM + `StateFlow`: `data/`, `player/`, `ui/touch/`, `ui/tv/`, `ui/theme/`.

## 3. 2 GB RAM Performance Rules (Mandatory on All Devices)
1. **ExoPlayer `DefaultLoadControl`:**
   - `minBufferMs = 10_000`, `maxBufferMs = 25_000`, `bufferForPlaybackMs = 2_000`, `bufferForPlaybackAfterRebufferMs = 4_000`.
   - `targetBufferBytes`: `24 MB` (Touch mode), `40 MB` (TV mode).
2. **Resolution Limits (`QualityPolicy`, applied through `TrackSelectionParameters`):** tracks above the limit are never selected, and the menus never offer them.
   - **TV Mode:** fixed cap `1920×1080` (`Otomatik (önerilen)`, `Çok net (1080p)`, `Net (720p)`, `Az internet (480p)`).
   - **Touch Mode:** the ceiling is the lowest of these, but at least 720p. It is worked out once per process (`DeviceProfile`):
     - **Screen:** the smallest of 720p, 1080p and 1440p that fills at least 85 % of the height a 16:9 picture gets on the panel.
     - **Device class:** 1440p only on tablets (smallest width ≥ 600dp) with at least 3.5 GiB RAM, otherwise 1080p. Never 4K.
     - **Decoder:** what a *hardware* H.264 decoder reports for 50 fps.
   - **Touch `Otomatik`** goes up to that ceiling, and stays at 720p on low-RAM devices and those with less than 2.5 GiB. It is also held at 720p while the network is metered (mobile data), and for a channel that starts while Android reports low memory. A quality chosen by hand is not held back by either.
   - **Decoder failure above 720p:** the same stream continues at 720p. After three such failures the process stays at 720p.
   - The MatePad T8 therefore keeps exactly `Otomatik (önerilen)`, `Net (720p)`, `Az internet (480p)`, `En az internet (360p)`.
3. **Coil Limits:** `MemoryCache` max `10%` of heap; `DiskCache` max `32 MB`.
4. **Compose & Build:** Enable R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) in `release`. No blur, heavy elevation shadows, or continuous animations on channel cards. Host `PlayerView` as a single stable instance inside `AndroidView` without resetting playback on recomposition.

## 4. Dual UI Routing & Manifest
- Declare both `LAUNCHER` and `LEANBACK_LAUNCHER` intent filters, plus a `320×180dp` `android:banner`.
- Set `android.hardware.touchscreen` and `android.software.leanback` to `required="false"`.
- **Auto-detect:** Default to TV UI if `UI_MODE_TYPE_TELEVISION` or `FEATURE_LEANBACK`; otherwise Touch UI.
- **Manual Override:** Settings → `Arayüz Modu` (`Otomatik` / `Tablet ve Telefon` / `TV Box`).
- **Icon:** an old wooden television with a lace cloth, one vector drawing for launcher, TV banner and README. The themed icon has a drawable of its own with real holes, because the system colors it in one tone.

### 4.1 Touch UI (`ui/touch` — Phone & Tablet)
- Launches directly to channel grid (`Favoriler` or category tabs: `Ulusal`, `Haber`, `Spor`, `Belgesel & Yaşam`, `Çocuk`, optional `Harici`).
- Responsive grid: 2 columns (phone), 3 portrait / 4 landscape (tablet).
- Cards: min `56dp` touch target, clear logo, `18sp` bold channel name, 1-line `Şu an: <title>` EPG text.
- Fullscreen player (`FLAG_KEEP_SCREEN_ON`, immersive mode): single tap toggles large 4-second auto-hide controls (`Önceki`, `Duraklat`/`Oynat`, `Ses açık`/`Sessiz`, `Kanal Listesi`, `Sonraki`, star, gear, `Geri`). One row from 500dp, otherwise three and two.
- Star and gear are at the top right. The star is filled for a favorite, and a tap names the new state for 2s. The gear opens the panel `Görüntü ve kalite` with picture shape and quality (§3.2, §4.3), which stays open after a choice. Below 500dp the channel texts have a line of their own.
- Fullscreen button: icon and text, at least 56dp high, in the lower right corner of the picture, 12dp from its edges but always above the bottom bar. It comes and goes with the other controls:

  | Situation | Button |
  |---|---|
  | Window higher than wide, picture on air | `Tam ekran` |
  | Enlarged with the button | `Küçült` |
  | Phone turned by hand | None, the picture is large already |
  | Opening, trying a backup, paused or failed | None: a message covers the picture |
  | Split screen | None: Android ignores the request there |

- Enlarged: the window is sideways, whichever way round the phone is held, also with the rotation locked, and without restarting playback. `Geri` and the system's Back first close an open panel, then turn the picture back, then leave the player. The picture stays enlarged across channels, pauses and errors; leaving the player gives the rotation back to the system. It does not turn back by itself when the phone is held upright.
- `targetSdk` stays 35 for this: for apps that target 36, Android 16 ignores requested orientations on screens of 600dp and more, so the button would do nothing on tablets there.
- Channel search: icon in the home top bar toggles a large search field with a one-tap clear button. Filters all channels live (§4.3); clearing or closing it restores the category tab.

### 4.2 TV UI (`ui/tv` — Next Start Pro / G10 Remote)
- **Startup:** Launches directly into **last watched channel fullscreen** (falls back to first default favorite on first run).
- **G10 Key Map (Player Overlay Closed):**
  - `DPAD_UP` / `CHANNEL_UP`: Next channel + 4s bottom info bar (channel, current program with start, end and progress, next program).
  - `DPAD_DOWN` / `CHANNEL_DOWN`: Previous channel + 4s bottom info bar.
  - `DPAD_CENTER` / `ENTER` / `DPAD_LEFT`: Open translucent left **Channel Drawer** (video keeps playing).
  - `DPAD_RIGHT`: Open right **Quick Menu** (`Duraklat`/`Oynat`, `Ses açık`/`Ses kapalı`, `Kalite`, `Görüntü`, `Favori`, `Tema`, `Ayarlar`).
  - `MEDIA_PLAY_PAUSE` / `MEDIA_PLAY` / `MEDIA_PAUSE` / `VOLUME_MUTE` (on remotes that have them): pause, resume and mute, also while an overlay is open.
  - `BACK`: Close open drawer/menu; when closed, require double-Back within 2s (`Çıkmak için tekrar Geri tuşuna basın`).
- **Info bar times:** `20.00 ▬▬▬▬──── 21.45` on a line of its own between `Şu an` and `Sonra`: `HH.mm` (`HH:mm` in English), 24 hours, in the device's time zone. The progress is worked out when the bar appears, then once a minute. Without a current program in the feed the line is left out.
- **Drawer Focus:** High-contrast `3dp` focus border + `1.04f` scale; rows show logo, `20sp` bold name, current & next program.
- **Schedule panel:** `340dp` beside the `460dp` drawer, so `160dp` of the picture stay visible: channel name, `Yayın akışı`, up to 6 programs that have not ended (start time, title on at most two lines) and `Sol ok: Kapat`. The current program is filled and shows its progress. It follows the focused row, never takes the focus itself and never shows the programs of another channel. Without data: `Yayın akışı bilgisi yok`. While it is open, the status card is not drawn. A fixed line below the list, `Sağ ok: Yayın akışı`, tells of it. The drawer always opens without it; a tap on it closes it. Keys while a channel row has the focus (a held key counts once):

  | Key | Panel closed | Panel open |
  |---|---|---|
  | `DPAD_RIGHT` | Opens it | Nothing |
  | `DPAD_LEFT` | Goes to the tabs | Closes it, focus stays on the row |
  | `BACK` | Closes the drawer | Closes the panel only |
  | `DPAD_UP` / `DPAD_DOWN` | Previous / next row | The same, and the panel follows |
  | `DPAD_UP` on the first row | Goes to the tabs | The same, and the panel closes |
  | `DPAD_CENTER` / `ENTER` | Plays the channel, closes the drawer | Plays the channel, closes both |

- **Search:** `Ara` at the top of the drawer opens a two-column panel: 6-column keypad (`A–Z`, `0–9`, `Boşluk`, `Sil`, `Temizle`) and live results. Never opens the system keyboard. `DPAD_RIGHT` at the keypad's edge goes to the first result, `DPAD_LEFT` back to the keypad; `BACK` clears the text, then returns to the drawer.

### 4.3 Shared
- **Language:** Settings → `Dil / Language`, the first section of both UIs: `Cihazın dili`, `Türkçe`, `English`. The last two are always named in their own language. Whoever updates from a version without this setting keeps Turkish; a new installation follows the device: English on an English device, Turkish on every other. A change applies at once, without a new activity and without touching playback. Channel and program names are never translated. Category names come from the channel list in Turkish; in English the app has its own for `ulusal`, `haber`, `spor`, `belgesel` and `cocuk`, and shows any other as in the list. `Varsayılanlara Sıfırla` keeps the language.
- **Search matching:** Ignores case, Turkish accents (`ı/İ`, `ç`, `ğ`, `ö`, `ş`, `ü`), spaces and punctuation, across all categories. Names that start with the query come first, then other names, then channels found only by one of their optional `aliases` in `channels.json`.
- **Görüntü (picture shape):** `Sığdır` (fit, default), `Doldur` (zoom) or `Esnet` (fill). On TV one press cycles through them in this order; touch picks one in the panel `Görüntü ve kalite`. One stored choice for both UIs.
- **Pause:** Stops the player completely (no buffer, traffic, fallback or recovery timers) until the user resumes, also across a visit to another app. Resuming loads the channel anew at the live edge.
- **Mute:** ExoPlayer volume only, never the device volume. Kept across channels until the process ends, not stored. A small `Ses kapalı` badge shows it while no controls are on screen.

## 5. Accessibility, Theme & Copy
- High-contrast Light & Dark palettes (WCAG AAA target) + System follow.
- All user-facing UI strings must be plain, elderly-friendly **Turkish** (`values`, quoted in this document) and equally plain **English** (`values-en`), with the same keys and placeholders. Texts of a dialog are read outside of it: its window starts again from the language of the device. Never expose raw HTTP/ExoPlayer error codes:
  - Retrying fallback: `"Yayın bağlanıyor, yedek kaynak deneniyor..."`
  - All streams failed: `"Bu kanal şu an yanıt vermiyor."` + large `"Tekrar Dene"` & `"Sonraki Kanal"` buttons.
  - Offline: `"İnternet bağlantısı yok. Wi-Fi bağlantınızı kontrol edin."`
- Keep advanced options (external M3U URL, remote JSON URL, UI mode) isolated inside Settings.

## 6. Channel Sources, Fallback Engine & EPG
- **Remote Config:** Fetch `channels.json` from configurable GitHub raw URL on launch; cache locally; fall back to cached file, then bundled `assets/default_channels.json`. The bundled file is a copy of the published list with real addresses (`scripts/sync-channels.sh`), so the first start also works while GitHub is unreachable.
- **Catching up:** When the app becomes visible or the connection returns, refresh the list if the last download is over 1h old, and the EPG if it is due (timers stand still in standby). After a channel failed on all sources, refresh the list if it is over 10min old; new addresses restart the channel by themselves.
- **Silent Fallback:** Each channel holds an ordered `streams` list with optional per-stream `userAgent` and `referer` applied via `OkHttpDataSource`. On HTTP 403/404/410, 8s timeout, or `SOURCE_ERROR`, silently advance to the next stream before showing an error.
  - **Fail fast:** Until the picture appears, any playlist error moves on at once if another source is left to try. Only a request without an answer is sent again first. Once it plays, Media3's own retries run first, hidden by the buffer.
  - **Silent servers (`PlaylistPatience`):** A playlist request without an answer is dropped after 2.5s and sent again, once if another source is left to try, otherwise twice; after that an address gets the full 8s, in case the server is just slow. A quality that did not answer is left out for 30s if there is another one. The last source left, often the only one, gets 20s to start instead of 8s. *Why:* the CDN of ATV and NOW answers most requests at once but leaves single ones hanging, and there is no other public address.
  - **Cooldown (`SourceHealth`):** A source that failed while the device was online is tried last for 2min, doubling with each failure up to 30min. It is never excluded, and it is back in its normal place after the cooldown or 10s of stable playback. Kept in memory only.
  - **Bounded recovery:** With all sources failed, the error stays on screen and the app tries again silently after 15, 30, 60, 120 and 240s, then stops. Not in the background.
  - **Quick zapping:** Channel steps less than 300ms apart only load the channel on which the user stops.
- **External M3U (Optional):** Toggleable single M3U URL in Settings. Parse `#EXTINF` (`tvg-name`, `tvg-logo`, `tvg-id`, `group-title`) into an isolated `Harici` category.
- **EPG (XMLTV):** Stream-parse `.xml` / `.xml.gz` from `epgUrl` using `XmlPullParser` (never load full file into RAM). Persist only the next 24h for active `epgId`s in Room; purge expired entries; refresh silently every 12h; degrade gracefully if unavailable. Up to 6 coming programs of one channel are read for the TV schedule panel, only while it is open.
