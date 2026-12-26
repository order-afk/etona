# Touch player: fewer buttons, one picture panel

- **Status:** approved by Emir, 2026-12-27
- **Repo:** `order-afk/etona`, based on `86355a9` (`v1.3.0`)
- **Path in the repo:** `docs/superpowers/specs/2026-12-27-touch-player-controls-design.md`
- **Touches:** SPEC §3.2 (labels), §4.1 and §4.3. The quality labels are shared, so they also change in the TV menu.

## Why

The touch player shows eight equal buttons at the bottom. Two of them, quality and picture shape, are set once and
then rarely touched. On a 640×360dp phone held sideways the controls cover about 72 % of the screen.

## Goals

1. Five buttons at the bottom: the ones used while watching.
2. Favorite as a star at the top right, always visible, filled when set.
3. A gear next to it opens one panel with picture shape and quality.
4. Quality names that say what they mean.

## Non-goals

- No portrait layout with the channel list below the video. That is a separate design.
- No touch lock, no "previous channel" row, no swipe gestures.
- No change to the TV layout, to the key map or to what `QualityPolicy` allows.

## Constraints

- Every button at least 56dp, plain Turkish, no text below 16sp.
- `PlayerView` stays one stable instance; opening the panel never restarts playback.
- No new dependency, permission or stored setting.

## Approaches

| | What it is | Trade-off |
|---|---|---|
| **Star outside, shape and quality in the gear (chosen by Emir, 2026-12-27)** | What changes per channel stays visible; what is set once moves away | Picture shape takes two taps instead of one |
| Quality and star in the gear, shape at the top right | Emir's first idea | Hides whether a channel is a favorite |
| All three at the top right | No panel for the shape | No room for the channel name on a phone held upright |

## Design

### Top bar

- `Geri`, channel texts, star, gear. Star and gear are 56dp icon buttons, as on the home screen.
- Below 500dp width the channel texts move to a second line and use the full width.
- Star: filled and in the accent color when set. A tap shows "Favorilere eklendi" or "Favorilerden çıkarıldı" for
  two seconds, in the notice that names the picture shape today. No star without a channel.
- The gear is announced as "Görüntü ve kalite", not as "Ayarlar", which is the name of the app's settings.

### Bottom bar

| Width | Layout |
|---|---|
| 500dp and more | One row: `Önceki`, `Duraklat`, `Ses açık`, `Kanallar`, `Sonraki` |
| Below 500dp | `Önceki`, `Duraklat`, `Sonraki`; below them `Ses açık`, `Kanallar` |

- From 640dp the label is `Kanal Listesi` in full.
- On the 640×360dp phone the controls then cover about 52 % instead of 72 %.

### Panel "Görüntü ve kalite"

- The existing side panel, in place of the quality panel. A tap outside, `Kapat` and Back close it.
- **Ekrana yerleşim:** `Sığdır`, `Doldur`, `Esnet` side by side, the active one marked.
- **Kalite:** one row per choice that the device offers.
- The panel stays open after a choice, so that the mark and the picture show the result.
- It scrolls. Today's quality panel does not: by its sizes, the fifth choice lies below the edge of a 360dp high screen.

### Quality names

| Choice | Today | New |
|---|---|---|
| Automatic | Otomatik (Maks. 1080p) | Otomatik (önerilen) |
| 1440 | 1440p | En net (1440p) |
| 1080 | 1080p | Çok net (1080p) |
| 720 | 720p | Net (720p) |
| 480 | 480p | Az internet (480p) |
| 360 | 360p | En az internet (360p) |

A name always belongs to the same height, so a MatePad T8 starts at "Net (720p)".

### Code notes

- `PlayerActions` can only cycle the shape today. It gets a second action that sets one shape; the TV menu keeps cycling.
- `favorites_empty` tells the user to press the "Favori" button, which has no label on touch any more. New text for both
  UIs: "Bir kanalı açıp yıldız düğmesine basın."

## Delivery

One PR, independent of the TV schedule work. It updates `SPEC.md` and `docs/SIDELOAD_CHECKLIST.md` and passes
`scripts/qa-gate.sh`.

## Tests

- **`TouchScreensTest`:** 3 + 2 buttons on a phone held upright, 5 in one row at 640dp; star state and notice; the panel
  offers all three shapes and only the qualities of the device, stays open after a choice and closes with Back first.
- **`TvScreensTest`:** new quality names; the shape still cycles with one press.
- **`UserPreferencesRepositoryTest`:** a shape set directly is stored and shared by both UIs.
- **On devices:** phone upright and sideways, MatePad T8. Change shape and quality while a channel plays: no black
  picture, no restart when only the shape changes.

## Decided while writing, open to change

- The limits of 500dp and 640dp, worked out from today's button widths.
- The panel stays open after a choice; today's quality panel closes.
- "Çok net" for 1080p, because some tablets also offer 1440p.
