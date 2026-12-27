# English in the app, and a new icon

- **Status:** approved by Emir, 2026-12-27
- **Repo:** `order-afk/etona`, based on `47765b4` (after `v1.4.1`)
- **Path in the repo:** `docs/superpowers/specs/2026-12-27-language-and-icon-design.md`
- **Touches:** SPEC §4, §4.2, §4.3, §5; both READMEs; launcher icon and TV banner

## Why

README.en.md explains the app to people who do not read Turkish, but the app itself speaks only Turkish. An English option
and an English page support each other, and both are needed before the app can go to any store. The icon, a white television
with a "play" triangle, looks like many others. The new one is a television from a grandparents' living room, which is whom
the app is made for.

## Goals

1. Everything the app says is available in plain English, chosen in the settings.
2. Nobody who uses the app today finds it in another language after the update.
3. An icon that is recognized at a glance, on phones, on the TV home screen and in the README.

## Non-goals

- No third language, no translated channel or program names, no change to `channels.json`.
- No entry in Android's own per-app language settings (Android 13 and later): the app has its own, which works the same on
  Android 8 to 16.
- Nothing for Google Play yet: the target SDK and the bundled channel list are a discussion of their own.

## Constraints

- No new dependency or permission, APK at most 4 MiB, 2 GB RAM.
- Changing the language must not restart the activity or the playback.
- `PlayerView` stays one stable instance.

## Approaches

| | What it is | Trade-off |
|---|---|---|
| **Inside Compose (chosen)** | The root provides a context and a configuration in the chosen language | No restart, no dependency; texts of a dialog must be read outside of it |
| `AppCompatDelegate.setApplicationLocales` | The library's way | Needs AppCompat and restarts the activity, which interrupts playback |
| Only the language of the device | No setting at all | Existing users with an English device would find an English app after the update |

## Design

### Language

- First section of the settings, on touch and TV: `Dil / Language` (in English `Language / Dil`) with `Cihazın dili`,
  `Türkçe`, `English`. The last two always stand in their own language, so that everyone finds the way back.
- `AppLanguage` is stored in DataStore under `language`. On the first start with this version it is settled once: an update
  (`firstInstallTime != lastUpdateTime`) gets `TURKISH`, a new installation `SYSTEM`.
- `SYSTEM` is English on an English device and Turkish on every other: whoever installs an app for Turkish television with a
  German phone most likely reads Turkish.
- Category names come from the channel list in Turkish. In English the app has names for the five ids it knows and shows any
  other as in the list.

### Icon

- An old wooden television: lace cloth with five scallops, yellow antenna and knobs, white triangle on a dark screen, on the
  brand blue `#0B3D91`.
- The same drawing for launcher, TV banner and `docs/images/logo.svg`.
- `ic_launcher_monochrome` is a drawable of its own, one path with real holes: for themed icons Android colors everything in
  one tone, and the holes and the screen would disappear.

### READMEs

- README.en.md shows the English screens, drawn into `docs/images/en/` by the same test as the Turkish ones.

## Tests

- `LocalizationTest`: which language applies when; categories are translated and names are not; dialogs speak the chosen
  language on a Turkish and on an English device; a change keeps the content and the activity.
- `StringsTest`: both languages have the same keys and placeholders, and no Turkish letter is left in the English texts.
- `UserPreferencesRepositoryTest`, `MainViewModelTest`: update and new installation, settled only once, kept by a reset.
- `TvScreensTest`: the remote reaches the three options, and the focus stays when the language changes.
- On devices: `docs/SIDELOAD_CHECKLIST.md` §4 and §5.

## Decided while building, open to change

- "Varsayılanlara Sıfırla" keeps the language, and its question says so. Otherwise an English reader could face a Turkish app.
- Times read `20:00` in English and `20.00` in Turkish.
- If the storage cannot be written, the app starts in Turkish instead of waiting.
