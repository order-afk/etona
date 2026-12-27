# TV Program Times and Schedule Panel Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Show start, end and progress of the current program in the TV info bar, and the next programs of the focused channel beside the channel drawer.

**Architecture:** The times are already in Room; they are passed on through `NowAndNext` and `ChannelUi`. The schedule is one more query for one channel, exposed as its own `StateFlow` that is null while no panel is open. The panel is part of the drawer overlay and never takes the focus.

**Tech Stack:** Kotlin, Compose for TV, Room, java.time, Robolectric with Compose UI tests.

**Spec:** `docs/superpowers/specs/2026-12-27-tv-schedule-panel-design.md`

**Path in the repo:** `docs/superpowers/plans/2026-12-27-tv-schedule-panel-plan.md`

**Pull requests:** Tasks 0–2 are the first, Tasks 3–5 the second, started from `main` after the first is merged. Start only after #22 (touch player controls) is merged.

## Global Constraints

- 2 GB RAM: no continuous animation, no blur, no second video surface. Progress is recomputed at most once a minute.
- No new dependency or permission. `app/schemas/` must not change. Release APK at most 4 MiB. Lint without warnings.
- All text is plain Turkish in `strings.xml`, at least 16sp. Times are `HH.mm`, 24 hours, in the device's time zone.
- The accent color is for the focus only: the progress bar uses the content color on a `borderVariant` track.
- A held key counts once. The Touch UI and the search panel do not change.
- New `ChannelUi` and `NowAndNext` fields go last and default to null; tests build both by position.
- Paths below are relative to `app/src/main/java/com/orderafk/sadetv/` and `app/src/test/java/com/orderafk/sadetv/`.
- No version bump; the release is a separate step.
- If Maven Central refuses Robolectric's graphics library (HTTP 429), do not wait for it. Run the tests in Robolectric's legacy graphics mode through a temporary Gradle init script outside the repository, as for #22, and say so in the pull request. CI with the normal settings then decides.

## Review Focus

1. The box starts with a wrong clock, or the feed has an end before its start: progress stays between 0 and 1. (Task 2)
2. The feed has a gap right now: no program is marked as current and no progress is shown. (Task 5)
3. The focus runs quickly through many rows: programs never appear under the name of another channel. (Tasks 4, 5)
4. The list is refreshed and becomes empty while the panel is open: the panel goes and the focus is on the tab. (Task 5)
5. System font at 130 %: the closing hint stays on screen; programs that do not fit are cut off at the bottom. (Task 5)

---

### Task 0: Two leftovers from #22

**Files:**
- Modify: `ui/tv/ChannelDrawer.kt`, `res/values/strings.xml`
- Test: `ui/tv/TvScreensTest.kt`, `ui/touch/TouchScreensTest.kt`

The empty favorites text now says "yıldız düğmesine basın". That is right on touch, but the TV menu calls the entry "Favorilere ekle". The TV gets its own text.

- [ ] **Step 1: Change the tests**

```kotlin
// TvScreensTest.drawer_emptyTabAndVanishingRowsDoNotTrapTheFocus, in place of the substring check
compose.onNodeWithText(
    "Henüz favori kanalınız yok.\nBir kanalı izlerken sağ oka basıp “Favorilere ekle”yi seçin.",
).assertIsDisplayed()

// TouchScreensTest.player_starNoticeDoesNotFollowToTheNextChannel, before `current = …`:
// without it the test also passes when no notice ever appears.
compose.onNodeWithText("Favorilerden çıkarıldı").assertIsDisplayed()
```

- [ ] **Step 2: Run both classes.** Expected: the TV test fails, the touch test passes.
- [ ] **Step 3: Add `tv_favorites_empty` with that text and use it in `ChannelDrawer`.** `favorites_empty` stays as it is for touch.
- [ ] **Step 4: Run `'*TvScreensTest'`, expect PASS, and commit** (`Tell TV users where to add a favorite`)

### Task 1: Pass on the times of the current program

**Files:**
- Modify: `data/epg/EpgRepository.kt`, `ui/UiState.kt`, `ui/MainViewModel.kt`
- Test: `data/epg/EpgRepositoryTest.kt`, `ui/MainViewModelTest.kt`

**Interfaces:**
- Produces: `NowAndNext(now, next, nowStart: Long? = null, nowStop: Long? = null)` and `ChannelUi(…, nowStart: Long? = null, nowStop: Long? = null)`, epoch milliseconds, both null when `now` is null.

- [ ] **Step 1: Extend the existing tests**

```kotlin
// EpgRepositoryTest.nowAndNext_handlesGapsAndChannelsIndependently
"a" to NowAndNext("A now", "A next", start, start + HOUR),
"b" to NowAndNext(null, "B next"),
"c" to NowAndNext("C now", null, start, start + 5 * HOUR),

// MainViewModelTest.epg_mapsNowAndNextAndFollowsTheClock, after the first await
assertEquals(60 * 60_000L, ui("a").nowStop!! - ui("a").nowStart!!)
assertNull("nothing on air yet", ui("c").nowStart)
```

`refresh_storesWindowAndServesNowAndNext` expects `NowAndNext("Now", "Next", start, start + HOUR)`.

- [ ] **Step 2: Run `./gradlew testDebugUnitTest --tests '*EpgRepositoryTest' --tests '*MainViewModelTest'`, expect a compile error**
- [ ] **Step 3: Implement both fields and their mapping**
- [ ] **Step 4: Run the same tests, expect PASS, and commit** (`Keep the times of the current program`)

### Task 2: Times and progress in the info bar

**Files:**
- Create: `ui/tv/ProgramTimes.kt`
- Modify: `ui/tv/TvPlayerScreen.kt`, `SPEC.md` §4.2, `docs/SIDELOAD_CHECKLIST.md` §5
- Test: create `ui/tv/ProgramTimesTest.kt`, extend `ui/tv/TvScreensTest.kt`

**Interfaces:**
- Consumes: `ChannelUi.nowStart`, `ChannelUi.nowStop`.
- Produces, all in `ProgramTimes.kt`:
  - `internal fun programTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String`
  - `internal fun programFraction(start: Long, stop: Long, now: Long): Float`
  - `@Composable internal fun rememberMinuteClock(clock: () -> Long): State<Long>`: the time now, then again at every full minute while composed
  - `@Composable internal fun ProgramProgress(start: Long, stop: Long, now: Long, modifier: Modifier = Modifier)`: the bar alone, tagged `PROGRAM_PROGRESS_TAG`, with `progressBarRangeInfo`
  - `TvPlayerScreen(…, clock: () -> Long = System::currentTimeMillis)`

- [ ] **Step 1: Write the failing tests**

```kotlin
// ProgramTimesTest
private val istanbul = ZoneId.of("Europe/Istanbul")
private fun at(text: String) = Instant.parse(text).toEpochMilli()

@Test
fun time_usesTheZoneAndTwentyFourHours() {
    assertEquals("20.00", programTime(at("2026-12-27T17:00:00Z"), istanbul))
    assertEquals("00.40", programTime(at("2026-12-27T21:40:00Z"), istanbul))
}

@Test
fun fraction_staysBetweenZeroAndOne() {
    assertEquals(0.4f, programFraction(start = 0, stop = 100, now = 40))
    assertEquals(0f, programFraction(start = 50, stop = 100, now = 10))
    assertEquals(1f, programFraction(start = 0, stop = 100, now = 500))
    assertEquals(0f, programFraction(start = 100, stop = 100, now = 100))
    assertEquals(0f, programFraction(start = 100, stop = 50, now = 70))
}

// TvScreensTest: `now` (a var) is passed as the clock; `onAir: ChannelUi.() -> ChannelUi`,
// by default unchanged, is applied to the playing channel in Player().
@Test
fun infoBar_showsTimesAndProgressOnceAMinute() {
    compose.mainClock.autoAdvance = false
    now = START + 42 * MINUTE
    onAir = { copy(now = "Çok uzun bir program adı ".repeat(12), nowStart = START, nowStop = START + 105 * MINUTE) }
    playback = PlaybackState.Paused(channel("u12")) // The bar stays.
    showPlayer()
    nextFrame()
    compose.onNodeWithText(programTime(START)).assertIsDisplayed() // Whatever the length of the title.
    compose.onNodeWithText(programTime(START + 105 * MINUTE)).assertIsDisplayed()
    progress().assertRangeInfoEquals(ProgressBarRangeInfo(0.4f, 0f..1f))

    now += 21 * MINUTE
    compose.mainClock.advanceTimeBy(MINUTE)
    nextFrame()
    progress().assertRangeInfoEquals(ProgressBarRangeInfo(0.6f, 0f..1f))
}

@Test
fun infoBar_withoutTimesLooksAsBefore() {
    showPlayer()
    infoBar().assertIsDisplayed()
    progress().assertDoesNotExist()
}
```

`START` is a full hour, `MINUTE` is `60_000L`, `progress()` finds `PROGRAM_PROGRESS_TAG`.

- [ ] **Step 2: Run `'*ProgramTimesTest'` and `'*TvScreensTest'`, expect a compile error**
- [ ] **Step 3: Implement.** The line stands between "Şu an" and "Sonra": start time, bar (takes the free width, at most 320dp), end time. It is left out when `nowStart` or `nowStop` is null.
- [ ] **Step 4: Update SPEC §4.2** (info bar: channel, current program with start, end and progress, next program) **and the checklist** ("The bar shows start and end of the program; the times match the broadcaster's schedule.")
- [ ] **Step 5: Run both classes, expect PASS, and commit** (`Show program times in the TV info bar`)
- [ ] **Step 6: Run `./scripts/qa-gate.sh` once, expect `QA gate passed`, and open the first pull request. Stop here until it is merged.**

### Task 3: Query the schedule of one channel

**Files:**
- Modify: `data/epg/EpgDatabase.kt`, `data/epg/EpgRepository.kt`
- Test: `data/epg/EpgRepositoryTest.kt`

**Interfaces:**
- Produces: `EpgDao.observeSchedule(epgId: String, nowMillis: Long, limit: Int): Flow<List<EpgProgram>>` and `EpgRepository.observeSchedule(epgId: String, nowMillis: Long): Flow<List<EpgProgram>>` with `const val SCHEDULE_SIZE = 6`.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test
fun schedule_listsTheNextSixThatHaveNotEnded() = runBlocking {
    enqueue(
        *Array(9) { program("a", it, it + 1, "A$it") },
        program("b", 2, 3, "B later"),
    )
    refresh(setOf("a", "b"))
    fun titles(id: String, at: Long) = runBlocking { repository.observeSchedule(id, at).first().map { it.title } }
    assertEquals(listOf("A0", "A1", "A2", "A3", "A4", "A5"), titles("a", now))
    assertEquals("A0 ends exactly now", listOf("A1", "A2", "A3", "A4", "A5", "A6"), titles("a", now + HOUR))
    assertEquals("nothing on air", listOf("B later"), titles("b", now))
    assertEquals(emptyList<String>(), titles("unknown", now))
}
```

- [ ] **Step 2: Run `'*EpgRepositoryTest'`, expect a compile error**
- [ ] **Step 3: Implement the query** (`epgId = :epgId AND stopMillis > :nowMillis`, ordered by `startMillis`, limited)
- [ ] **Step 4: Run `'*EpgRepositoryTest'`, expect PASS; `git status --porcelain app/schemas` prints nothing; commit** (`Read the schedule of one channel`)

### Task 4: The schedule in the view model

**Files:**
- Modify: `ui/UiState.kt`, `ui/MainViewModel.kt`
- Test: `ui/MainViewModelTest.kt`

**Interfaces:**
- Consumes: `EpgRepository.observeSchedule`.
- Produces:
  - `@Immutable data class ProgramUi(val title: String, val start: Long, val stop: Long)`
  - `@Immutable data class ScheduleUi(val channelId: String, val programs: List<ProgramUi>)`
  - `fun MainViewModel.showSchedule(channelId: String?)`, null when no panel is open
  - `val MainViewModel.schedule: StateFlow<ScheduleUi?>`, null while nothing is asked for

- [ ] **Step 1: Write the failing tests** (add `model.schedule` to the flows collected in `start`)

```kotlin
private fun titles() = model.schedule.value?.programs?.map { it.title }

@Test
fun schedule_followsTheChannelAndTheClock() {
    val epg = server.text(
        "/epg.xml",
        "<tv>" + program("epg.a", 0, 1, "Haberler") + program("epg.a", 1, 2, "Dizi") + program("epg.c", 0, 2, "Spor") + "</tv>",
    )
    start(config(epgUrl = epg))
    await("programs") { ui("a").now == "Haberler" }
    assertNull("nobody asked", model.schedule.value)

    model.showSchedule("a")
    await("schedule of a") { model.schedule.value?.channelId == "a" && titles() == listOf("Haberler", "Dizi") }
    model.showSchedule("b") // Has no epgId.
    model.showSchedule("c")
    await("schedule of c") { model.schedule.value?.channelId == "c" && titles() == listOf("Spor") }
    model.showSchedule("b")
    await("no programs") { model.schedule.value == ScheduleUi("b", emptyList()) }

    model.showSchedule("a")
    now += 60 * 60_000
    await("next hour", timeoutMs = 70_000, stepMs = 500) { titles() == listOf("Dizi") }
    model.showSchedule(null)
    await("closed") { model.schedule.value == null }
}

@Test
fun schedule_brokenDatabaseIsEmpty() {
    database.openHelper.writableDatabase.execSQL("DROP TABLE programs")
    start()
    model.showSchedule("a")
    await("empty") { model.schedule.value == ScheduleUi("a", emptyList()) }
    assertEquals(listOf("a", "c"), shown())
}
```

- [ ] **Step 2: Run `'*MainViewModelTest'`, expect a compile error**
- [ ] **Step 3: Implement.** Take the minute ticker out of `epg` as `minutes: Flow<Long>` and use it for both. Trim `epgId` as `channelModels` does. The channel id travels with the programs through one `flatMapLatest`, so the two can never belong to different channels. Use `whileUiActive(null)`.
- [ ] **Step 4: Run `'*MainViewModelTest'`, expect PASS, and commit** (`Offer the schedule of the asked channel`)

### Task 5: The panel beside the drawer

**Files:**
- Create: `ui/tv/SchedulePanel.kt`
- Modify: `ui/tv/ChannelDrawer.kt`, `ui/tv/TvPlayerScreen.kt`, `ui/tv/TvApp.kt`, `res/values/strings.xml`, `SPEC.md` §4.2 and §6, `docs/SIDELOAD_CHECKLIST.md` §5
- Test: `ui/tv/TvScreensTest.kt`

**Interfaces:**
- Consumes: `ScheduleUi`, `showSchedule`, `programTime`, `ProgramProgress`, `rememberMinuteClock`.
- Produces:
  - `internal val SchedulePanelWidth = 340.dp`, `internal const val SCHEDULE_PANEL_TAG = "schedule_panel"`
  - `@Composable internal fun SchedulePanel(channel: ChannelUi, schedule: ScheduleUi?, now: Long, onClose: () -> Unit)`
  - `TvPlayerActions.onShowSchedule(channelId: String?)`
  - `TvPlayerScreen(…, schedule: ScheduleUi?)`, which owns `scheduleOpen` and hands it to `ChannelDrawer` with `onScheduleOpen: (Boolean) -> Unit`

- [ ] **Step 1: Extend the fake.** `onShowSchedule` stores the id in `scheduleFor` and records no event. `Player()` passes `scheduleOverride ?: scheduleFor?.let { ScheduleUi(it, programs(it)) }`. `programs(id)` is a var that returns by default two programs, "Akış $id 1" (`START` to `START + 60 * MINUTE`) and "Akış $id 2" (the hour after); `now` is `START + 30 * MINUTE`.

```kotlin
private fun panel() = compose.onNodeWithTag(SCHEDULE_PANEL_TAG)
private fun inPanel(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag(SCHEDULE_PANEL_TAG)))
private fun openPanel() { press(Key.DirectionLeft); press(Key.DirectionRight) }
```

- [ ] **Step 2: Write the failing tests**

```kotlin
@Test
fun schedule_opensWithRightAndFollowsTheFocus() {
    showPlayer()
    press(Key.DirectionLeft)
    panel().assertDoesNotExist()
    compose.onNodeWithText("Sağ ok: Yayın akışı").assertIsDisplayed()
    press(Key.DirectionRight)
    focused("Ulusal 12")
    inPanel("Ulusal 12").assertIsDisplayed()
    inPanel("Akış u12 1").assertIsDisplayed()
    inPanel(programTime(START)).assertIsDisplayed()
    progress().assertRangeInfoEquals(ProgressBarRangeInfo(0.5f, 0f..1f))
    press(Key.DirectionRight) // Nothing more to open.
    press(Key.DirectionDown)
    focused("Ulusal 13")
    inPanel("Akış u13 1").assertIsDisplayed()
    inPanel("Akış u12 1").assertDoesNotExist()
}

@Test
fun schedule_leftAndBackCloseOnlyThePanel() {
    showPlayer()
    press(Key.DirectionLeft)
    for (key in listOf(Key.DirectionLeft, Key.Back)) {
        press(Key.DirectionRight)
        panel().assertExists()
        press(key)
        panel().assertDoesNotExist()
        focused("Ulusal 12")
    }
    assertNull(scheduleFor)
    press(Key.Back)
    compose.onNodeWithText("İzleniyor").assertDoesNotExist()
}

@Test
fun schedule_heldKeysCountOnce() {
    showPlayer()
    openPanel()
    compose.onRoot().performKeyInput {
        keyDown(Key.DirectionLeft)
        advanceEventTime(3_000)
        keyUp(Key.DirectionLeft)
    }
    compose.waitForIdle()
    panel().assertDoesNotExist()
    focused("Ulusal 12") // Not on to the tabs.
}

@Test
fun schedule_leavingTheRowsClosesIt() {
    current = "u0"
    showPlayer()
    openPanel()
    press(Key.DirectionUp)
    focusedTab("Ulusal")
    panel().assertDoesNotExist()
}

@Test
fun schedule_okPlaysAndTheDrawerReopensWithoutIt() {
    showPlayer()
    openPanel()
    press(Key.DirectionDown)
    press(Key.DirectionCenter)
    assertEquals("zap u13", events.last())
    panel().assertDoesNotExist()
    press(Key.DirectionLeft)
    focused("Ulusal 13")
    panel().assertDoesNotExist()
}

@Test
fun schedule_withoutProgramsSaysSo_butNotWhileLoading() {
    programs = { emptyList() }
    showPlayer()
    openPanel()
    inPanel("Yayın akışı bilgisi yok").assertIsDisplayed()
    scheduleOverride = ScheduleUi("u3", listOf(ProgramUi("Başka kanal", START, START + 60 * MINUTE)))
    compose.waitForIdle()
    inPanel("Başka kanal").assertDoesNotExist()
    inPanel("Yayın akışı bilgisi yok").assertDoesNotExist()
}

@Test
fun schedule_gapInTheFeedMarksNothingAsCurrent() {
    programs = { listOf(ProgramUi("Sonraki program", START + 45 * MINUTE, START + 90 * MINUTE)) }
    showPlayer()
    openPanel()
    inPanel("Sonraki program").assertIsDisplayed()
    progress().assertDoesNotExist()
}

@Test
fun schedule_emptiedListClosesIt() {
    current = "h0"
    category = "haber"
    showPlayer()
    openPanel()
    newsEmpty = true
    compose.waitForIdle()
    panel().assertDoesNotExist()
    press(Key.DirectionDown)
    focusedTab("Haber")
}

@Test
fun schedule_hidesTheStatusCardUntilItCloses() {
    showPlayer()
    openPanel()
    playback = PlaybackState.Failed(channel("u12"), FailureReason.OFFLINE, listOf(PlaybackAction.RETRY))
    compose.waitForIdle()
    compose.onNodeWithText("Tekrar Dene").assertDoesNotExist()
    press(Key.Back)
    compose.onNodeWithText("Tekrar Dene").assertExists()
    press(Key.Back)
    focused("Tekrar Dene")
}

@Test
fun schedule_longTitlesAndLargeFontKeepTimesAndHint() {
    fontScale = 1.3f // Player() is wrapped in LocalDensity with this scale; default 1f.
    programs = { List(6) { i -> ProgramUi("Çok uzun bir program adı ".repeat(8), START + i * 60 * MINUTE, START + (i + 1) * 60 * MINUTE) } }
    showPlayer()
    openPanel()
    inPanel(programTime(START)).assertIsDisplayed()
    inPanel("Sol ok: Kapat").assertIsDisplayed()
}

@Test
fun schedule_aFingerClosesIt() {
    showPlayer()
    openPanel()
    panel().performTouchInput { click(center) }
    compose.waitForIdle()
    panel().assertDoesNotExist()
    compose.onNodeWithText("İzleniyor").assertIsDisplayed()
}
```

- [ ] **Step 3: Run `'*TvScreensTest'`, expect a compile error**

- [ ] **Step 4: Implement**
  - Strings: `schedule` "Yayın akışı", `schedule_empty` "Yayın akışı bilgisi yok", `tv_schedule_hint` "Sağ ok: Yayın akışı", `tv_schedule_close` "Sol ok: Kapat".
  - Panel: channel name, `schedule`, programs, and `tv_schedule_close` pinned at the bottom. Time and title in `bodyMedium`, titles on at most two lines. The program with `start <= now < stop` gets `primaryContainer` and `ProgramProgress`. The program area takes the remaining height and clips. If `schedule?.channelId != channel.id`, the area stays blank. Nothing is focusable and nothing is a live region.
  - Row keys in `ChannelBrowser`, held keys ignored but consumed: Right opens; Left closes if open, otherwise goes to the tabs; Up on the first row closes and goes to the tabs. Back closes the panel through a `BackHandler(enabled = scheduleOpen)`, as `QuickMenu` does for its pages.
  - The panel is drawn only if the row that has or takes the focus exists in `state.channels`; opening the search, switching the tab and opening the drawer set `scheduleOpen` to false.
  - `onShowSchedule` gets the id of that row while open, and null when closed or disposed.
  - `StatusCard` is not composed while the drawer shows the panel.
  - `tv_schedule_hint` is a fixed line below the list, only when the list has channels.

- [ ] **Step 5: Update SPEC.** §4.2: the key table of the design, the panel, the hint. §6 EPG: up to 6 coming programs of one channel, read only while the panel is open. **Checklist §5:** "In the list, right shows the coming programs of the channel; up and down change them; left or Geri closes only the panel", and "Walk through 20 channels with the panel open: the picture keeps running. Compare `dumpsys meminfo` before and after."

- [ ] **Step 6: Run `'*TvScreensTest'`, expect PASS, and commit** (`Show the schedule of the focused channel`)
- [ ] **Step 7: Run `./scripts/qa-gate.sh` once, expect `QA gate passed`, and open the second pull request.**
