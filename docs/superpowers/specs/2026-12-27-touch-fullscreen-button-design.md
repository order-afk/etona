# Touch player: a fullscreen button on the picture

- **Status:** approved by Emir, 2026-12-27
- **Repo:** `order-afk/etona`, based on `9f0dab4` (`v1.4.0`)
- **Path in the repo:** `docs/superpowers/specs/2026-12-27-touch-fullscreen-button-design.md`
- **Touches:** SPEC §4.1. Touch UI only.

## Why

The player already hides the system bars, so it is "fullscreen" at all times. But on a phone held upright a 16:9
picture fills only about 26 % of the screen (393×851dp), and sideways about 82 %. Turning the phone is not enough for
people who keep the rotation locked, which many do. They have no way to a large picture today.

## Goals

1. One tap turns the picture sideways, also with the rotation locked.
2. The way back is just as plain, and nobody leaves the channel by mistake.
3. The five buttons at the bottom, the star and the gear stay exactly as they are.

## Non-goals

- No sixth button at the bottom, no third icon at the top, no entry in the gear panel.
- No double tap or other gesture. No stored setting. Nothing on TV.
- The picture does not turn back by itself when the phone is held upright again.

## Constraints

- At least 56dp high, with a text beside the icon, in plain Turkish.
- `PlayerView` stays one stable instance; turning never restarts playback. The activity already handles
  `orientation` and `screenSize` itself.
- No new dependency or permission.
- `targetSdk` stays 35. For apps that target 36, Android 16 ignores requested orientations on screens of 600dp and more,
  so the button would do nothing on tablets there.

## Approaches

| | What it is | Trade-off |
|---|---|---|
| **On the picture, lower right corner (chosen by Emir, 2026-12-27)** | Where video apps have it, in reach of the thumb | Covers a corner of the picture while the controls show |
| Sixth button at the bottom | Next to `Kanallar` | Back to the crowded bar that v1.4.0 removed |
| Third icon at the top right | Next to star and gear | Far from the thumb and without a text |
| In the gear panel | Below the picture shape | Two taps, and nobody looks there |

## Design

### The button

- Icon and text: `Tam ekran`, and `Küçült` while the picture is enlarged. It looks like the `Geri` button: same height,
  shape and colors, plus the thin border of the bottom buttons, so that it stands out from the picture.
- 12dp from the right edge and 12dp above the lower edge of the picture, but never below the top of the bottom bar.
  With `Doldur` and `Esnet` the picture fills the window, so the button stands right above the bar.
- It comes and goes with the other controls.

### When it is there

| Situation | Button |
|---|---|
| Window higher than wide, picture on air | `Tam ekran` |
| Enlarged with the button | `Küçült` |
| Phone turned by hand | None, the picture is large already |
| Opening, trying a backup, paused or failed | None: a message covers the picture |
| Split screen | None: Android ignores the request there |

### Behavior

- Enlarged means: the window is sideways, whichever way round the phone is held, also with the rotation locked.
- `Geri` and the system's Back first close an open panel, then turn the picture back, then leave the player.
- The picture stays enlarged across channels, pauses and errors. Leaving the player gives the rotation back to the system.

## Tests

- **`TouchScreensTest`:** place and size, both ways, the order of Back, every row of the table above, across channels,
  leaving the player.
- **On a phone, with the rotation locked and unlocked:** no black picture, no restart, and the home screen is upright
  again after leaving.
- **On the MatePad T8:** the same, held upright.

## Decided while writing, open to change

- The button also hides while a channel opens. The message "Yayın açılıyor…" would otherwise touch it on small phones.
- No automatic way back when the phone is turned upright: with a locked rotation it could not be told apart from
  the position in which the button was pressed.
