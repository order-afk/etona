# TV program times and schedule panel

- **Status:** approved by Emir, 2026-12-27
- **Repo:** `order-afk/etona`, based on `86355a9` (`v1.3.0`)
- **Path in the repo:** `docs/superpowers/specs/2026-12-27-tv-schedule-panel-design.md`
- **Touches:** SPEC §4.2 and §6. TV UI only.

## Why

The TV UI shows what is on now and what comes next, but not when. Whoever holds the remote cannot tell
whether a film has just started or is about to end, or what is on tonight. The times are already stored on the device.

## Goals

1. The info bar shows start time, end time and progress of the current program.
2. In the channel drawer, right shows the coming programs of the focused channel.

## Non-goals

- No home menu, film or series screens, or preview window. The TV still starts on the last channel, fullscreen.
- No grid of all channels, no reminders, no catch-up TV.
- No change to the Touch UI or to the search panel.
- Screen-edge margins are a separate decision, after a look at the real TV.

## Constraints

- 2 GB RAM: no continuous animation, no blur, no second video surface.
- Permissions stay `INTERNET` and `ACCESS_NETWORK_STATE`. No new dependency. APK stays under 4 MiB.
- No change to the Room schema: `app/schemas/.../1.json` stays as it is.
- Plain Turkish, no text below 16sp, every action reachable with the G10 remote.

## Approaches

| | What it is | Trade-off |
|---|---|---|
| **A. Beside the list (chosen by Emir, 2026-12-27)** | A second panel next to the drawer that follows the focused row | Browsing and reading in one place; covers most of the picture |
| B. In place of the list | Opens like the search does | Calmer, but one trip in and out per channel |
| C. Fullscreen grid | All channels against time | Small cells and movement in two directions; the most work |

## Design

### 1. Info bar

- A line between "Şu an" and "Sonra": `20.00 ▬▬▬▬──── 21.45`. The times stand beside the bar, not after the
  title, so that a long title cannot cut them off.
- 24-hour clock with a dot, in the time zone of the device.
- Progress is worked out when the bar appears, then once a minute while it stays, as it does during a pause.
- No current program in the feed: the line is left out and the bar looks as it does today.

### 2. Schedule panel

- 340dp wide, right of the 460dp drawer. 160dp of the picture stay visible.
- Content: channel name, "Yayın akışı", up to 6 programs that have not ended (time, title on at most two lines),
  and "Sol ok: Kapat" at the bottom. The current program has a filled background and the progress bar.
- The progress bar never uses the yellow or blue of the focus border, which is reserved for the focus.
- Nothing in it can be focused. The focus stays in the channel list, so there is no new place to get lost in.
- It follows the focused channel. Programs of the previous channel are never shown under a new name.
- No data: "Yayın akışı bilgisi yok". Known cases are Power Dance and PowerTürk Akustik, which have no EPG id.

Keys while a channel row has the focus:

| Key | Panel closed | Panel open |
|---|---|---|
| Right | Opens it | Nothing |
| Left | Goes to the tabs (as today) | Closes it, focus stays on the row |
| Back | Closes the drawer (as today) | Closes the panel only |
| Up / Down | Previous / next row | The same, and the panel follows |
| Up on the first row | Goes to the tabs (as today) | The same, and the panel closes |
| OK | Plays the channel, closes the drawer | Plays the channel, closes both |

- A held key counts once.
- The drawer always opens with the panel closed.
- The drawer gets a fixed last line, "Sağ ok: Yayın akışı". Without it nobody would find the panel. It costs about
  a third of a row.
- Finger: a tap on the panel closes it. Opening it takes a remote.
- While the panel is open, the status card ("Bu kanal şu an yanıt vermiyor." and the like) is not drawn, because
  only a strip of it would be visible. It is back when the panel closes.

### 3. Data

- `EpgDao`: one new query for a single `epgId`, `stopMillis > now`, ordered by `startMillis`, limit 6. The primary
  key already covers it.
- `NowAndNext` and `ChannelUi` also carry start and end of the current program. New `ChannelUi` fields go last and
  have defaults, because tests build it by position.
- The view model holds the id of the channel whose schedule is open, null otherwise. Without an open panel nothing
  is queried. A program that ends drops out with the existing one-minute clock.
- A damaged EPG database shows "Yayın akışı bilgisi yok" and never hides channels, as today.

## Delivery

| PR | Content |
|---|---|
| 1 | Times and progress in the info bar |
| 2 | Schedule panel |

Each PR updates `SPEC.md` and `docs/SIDELOAD_CHECKLIST.md` and passes `scripts/qa-gate.sh`.

## Tests

- **`EpgRepositoryTest`:** order, limit, expired programs, a gap at the current time, unknown id.
- **`MainViewModelTest`:** the schedule follows the channel and the clock; no query without an open panel; a broken
  database yields an empty schedule.
- **`TvScreensTest`:** every row of the key table, held keys, "no data", long titles that keep their times, the
  panel closing by finger, focus after closing.
- **On the Next Start Pro 4K:** walk through 20 channels with the panel open while the picture keeps running; compare
  memory before and after.

## Decided while writing, open to change

- 6 programs, 340dp, titles on up to two lines.
- The hint line in the drawer and its wording.
- No spoken announcement when the panel follows the focus: a screen reader would read 6 programs at every step.
