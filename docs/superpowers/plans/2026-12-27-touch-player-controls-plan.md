# Touch Player Controls Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Five buttons at the bottom of the touch player, a star and a gear at the top right, and one panel for picture shape and quality with plain Turkish names.

**Architecture:** All state stays in `MainViewModel`; the screen stays stateless apart from which panel is open. The quality panel becomes the picture panel in its own file. Quality labels become plain string resources that both UIs share.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), DataStore, Robolectric with Compose UI tests.

**Spec:** `docs/superpowers/specs/2026-12-27-touch-player-controls-design.md`

**Path in the repo:** `docs/superpowers/plans/2026-12-27-touch-player-controls-plan.md`

## Global Constraints

- Every button at least 56dp. No text below 16sp. All user-facing text is plain Turkish and lives in `strings.xml`.
- `PlayerView` stays one stable instance; opening the panel or changing the shape never restarts playback.
- No new dependency, permission or stored setting. Release APK at most 4 MiB. Lint without warnings, so strings that lose their last use are deleted.
- `QualityPolicy` and the TV layout and key map do not change. The TV menu keeps cycling the shape with one press.
- Paths below are relative to `app/src/main/java/com/orderafk/sadetv/` and `app/src/test/java/com/orderafk/sadetv/`.
- No version bump; the release is a separate step.

## Review Focus

1. Phone held sideways, 360dp high: the panel is taller than the screen, yet every quality can be reached. (Task 3)
2. Channel changes right after a tap on the star: no notice about the next channel, whose star may differ. (Task 3)
3. Star tapped twice quickly: the notice names the final state. (Task 3)
4. No channel selected yet: no star, and the gear still works. (Task 3)
5. System font at 150 %: labels may be cut off, but all five buttons are on screen and at least 56dp high. (Task 4)

---

### Task 1: Plain quality names

**Files:**
- Modify: `ui/SettingsTexts.kt`, `ui/touch/PlayerScreen.kt`, `ui/tv/QuickMenu.kt`, `res/values/strings.xml`, `SPEC.md` §3.2
- Test: `ui/touch/TouchScreensTest.kt`, `ui/tv/TvScreensTest.kt`

**Interfaces:**
- Produces: `@get:StringRes internal val VideoQuality.label: Int`, in the style of `AspectMode.label`. It replaces `VideoQuality.label(policy)`.

- [ ] **Step 1: Change the expected texts in the existing tests**

| Test | Old | New |
|---|---|---|
| `player_controlsReachTheirActions` | `Otomatik (Maks. 720p)` | `Otomatik (önerilen)` |
| `player_offersWhatTheDeviceCanShow` | `Otomatik (Maks. 1080p)`, `1440p`, `1080p` | `Otomatik (önerilen)`, `En net (1440p)`, `Çok net (1080p)` |
| `menu_offersQualityFavoriteThemeAndSettings` | `Otomatik (Maks. 1080p)`, `720p` | `Otomatik (önerilen)`, `Net (720p)` |
| `finger_usesDrawerAndMenu` | `480p` | `Az internet (480p)` |

- [ ] **Step 2: Run them, expect FAIL**

`./gradlew testDebugUnitTest --tests '*TouchScreensTest' --tests '*TvScreensTest'`

- [ ] **Step 3: Implement `VideoQuality.label` with these strings and update the three callers**

`quality_auto` "Otomatik (önerilen)", `quality_1440` "En net (1440p)", `quality_1080` "Çok net (1080p)", `quality_720` "Net (720p)", `quality_480` "Az internet (480p)", `quality_360` "En az internet (360p)". Delete `quality_height`.

- [ ] **Step 4: Update SPEC §3.2** where it lists the menu labels for TV and for the MatePad T8.

- [ ] **Step 5: Run the same tests, expect PASS, and commit** (`Name the qualities in plain words`)

### Task 2: Set the picture shape directly

**Files:**
- Modify: `data/settings/UserPreferencesRepository.kt`, `ui/MainViewModel.kt`, `ui/ScreenActions.kt`, `ui/tv/TvPlayerScreen.kt` (interface), `ui/tv/TvApp.kt`
- Test: `data/settings/UserPreferencesRepositoryTest.kt`, `ui/MainViewModelTest.kt`

**Interfaces:**
- Produces: `suspend fun UserPreferencesRepository.setAspectMode(mode: AspectMode)`; `fun MainViewModel.setAspectMode(mode: AspectMode)`; `PlayerActions.onSelectAspectMode(mode: AspectMode)`.
- `onCycleAspectMode()` moves from `PlayerActions` to `TvPlayerActions`, implemented in `ViewModelTvActions`. Until Task 3 removes the "Görüntü" button, that button calls `onSelectAspectMode(state.aspectMode.next())`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// UserPreferencesRepositoryTest
@Test
fun aspectMode_canBeSetDirectly_andCyclingGoesOnFromThere() = runBlocking {
    repository.setAspectMode(AspectMode.FILL)
    assertEquals(AspectMode.FILL, current().aspectMode)
    repository.cycleAspectMode()
    assertEquals(AspectMode.FIT, current().aspectMode)
}

// MainViewModelTest
@Test
fun aspectMode_setOnTouchIsUsedByTheTv() {
    start()
    model.setAspectMode(AspectMode.FILL)
    await("stretched") { model.player.value.aspectMode == AspectMode.FILL }
    start(isTelevision = true)
    await("remembered") { model.player.value.aspectMode == AspectMode.FILL }
}
```

- [ ] **Step 2: Run both classes, expect a compile error on `setAspectMode`**
- [ ] **Step 3: Implement the three signatures and move `onCycleAspectMode`.** In both screen tests the fakes record `events += "aspect $mode"` for the new action and store the mode; the TV fake keeps `"aspect"` for cycling. `player_aspectButtonCyclesAndBrieflyNamesTheMode` now expects `aspect ZOOM`, `aspect FILL`, `aspect FIT`.
- [ ] **Step 4: Run `'*UserPreferencesRepositoryTest'`, `'*MainViewModelTest'` and both screen tests, expect PASS, and commit** (`Let the touch player set a picture shape directly`)

### Task 3: Star, gear and the picture panel

**Files:**
- Create: `ui/touch/PicturePanel.kt`
- Modify: `ui/touch/PlayerScreen.kt`, `res/values/strings.xml`, `SPEC.md` §4.1 and §4.3
- Test: `ui/touch/TouchScreensTest.kt`

**Interfaces:**
- Consumes: `VideoQuality.label` (Task 1), `onSelectAspectMode` (Task 2), `LargeIconButton` from `Components.kt`.
- Produces: `internal fun PicturePanel(aspectMode: AspectMode, quality: VideoQuality, options: List<VideoQuality>, onAspectMode: (AspectMode) -> Unit, onQuality: (VideoQuality) -> Unit)`, content only, shown inside the existing `SidePanel`. `PanelRow` becomes `internal`. `Panel.QUALITY` becomes `Panel.PICTURE`.

- [ ] **Step 1: Prepare the test state.** Replace the fixed channel in `showPlayer` by `private var current by mutableStateOf<ChannelUi?>(channels[0])`; `onToggleFavorite` also flips `isFavorite` of `current`.

- [ ] **Step 2: Write the failing tests** (`player_aspectButtonCyclesAndBrieflyNamesTheMode` is replaced by the first)

```kotlin
@Test
fun player_picturePanelSetsShapeAndQualityAndStaysOpen() {
    showPlayer(PlaybackState.Playing(CHANNEL))
    controls("Görüntü ve kalite").assertHeightIsAtLeast(56.dp).performClick()
    compose.onNodeWithText("Sığdır").assertIsSelected()
    for (shape in listOf("Doldur", "Esnet", "Sığdır")) {
        compose.onNodeWithText(shape).assertHeightIsAtLeast(56.dp).performClick()
        compose.onNodeWithText(shape).assertIsSelected()
    }
    compose.onNodeWithText("Az internet (480p)").performClick()
    compose.onNodeWithText("Kapat").assertIsDisplayed()
    assertEquals(listOf("aspect ZOOM", "aspect FILL", "aspect FIT", "quality P480"), events)
    pressBack()
    compose.onNodeWithText("Kapat").assertDoesNotExist()
    assertFalse("exit" in events)
}

@Test
@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
fun player_picturePanelScrollsOnALowScreen() {
    showPlayer(PlaybackState.Playing(CHANNEL))
    controls("Görüntü ve kalite").performClick()
    compose.onNodeWithText("En az internet (360p)").performScrollTo().assertIsDisplayed().performClick()
    assertEquals(listOf("quality P360"), events)
}

@Test
fun player_starShowsAndNamesTheNewState() {
    compose.mainClock.autoAdvance = false
    showPlayer(PlaybackState.Playing(CHANNEL))
    nextFrame()
    controls("Favorilerden çıkar").assertHeightIsAtLeast(56.dp).performClick()
    nextFrame(); nextFrame()
    compose.onNodeWithText("Favorilerden çıkarıldı").assertIsDisplayed()
    controls("Favorilere ekle").performClick() // Quickly again: the notice names the final state.
    nextFrame(); nextFrame()
    compose.onNodeWithText("Favorilere eklendi").assertIsDisplayed()
    compose.onNodeWithText("Favorilerden çıkarıldı").assertDoesNotExist()
    compose.mainClock.advanceTimeBy(2_500)
    nextFrame()
    compose.onNodeWithText("Favorilere eklendi").assertDoesNotExist()
}

@Test
fun player_starNoticeDoesNotFollowToTheNextChannel() {
    compose.mainClock.autoAdvance = false
    showPlayer(PlaybackState.Playing(CHANNEL))
    nextFrame()
    controls("Favorilerden çıkar").performClick()
    nextFrame(); nextFrame()
    current = channels[2].copy(isFavorite = true)
    nextFrame(); nextFrame()
    compose.onNodeWithText("Favorilere eklendi").assertDoesNotExist()
    compose.onNodeWithText("Favorilerden çıkarıldı").assertDoesNotExist()
}

@Test
fun player_withoutAChannelHasTheGearButNoStar() {
    current = null
    showPlayer(PlaybackState.Idle)
    controls("Favorilere ekle").assertDoesNotExist()
    controls("Favorilerden çıkar").assertDoesNotExist()
    controls("Görüntü ve kalite").assertIsDisplayed()
}
```

In `player_controlsReachTheirActions` and `player_offersWhatTheDeviceCanShow`, open the panel with `controls("Görüntü ve kalite")`. In `player_controlsReachTheirActions`, press `Kapat` before `Geri`. In `home_withoutFavorites_explainsHowToAddOne`, expect the new `favorites_empty`.

- [ ] **Step 3: Run `'*TouchScreensTest'`, expect FAIL**

- [ ] **Step 4: Implement**
  - Strings: `picture_panel` "Görüntü ve kalite", `picture_shape` "Ekrana yerleşim", `favorite_added` "Favorilere eklendi", `favorite_removed` "Favorilerden çıkarıldı", `favorites_empty` "Henüz favori kanalınız yok.\nBir kanalı açıp yıldız düğmesine basın." Delete `aspect_current`.
  - Top bar: star (`ic_star` in the primary color, or `ic_star_outline`; descriptions `remove_favorite` / `add_favorite`), then gear (`ic_settings`, description `picture_panel`), both 56dp. Below 500dp width the channel texts take a second line of their own.
  - `PicturePanel`: vertical scroll; heading `picture_shape` with three equal `selectable` chips in one row; heading `quality` with one `PanelRow` per option. A choice does not close the panel.
  - Rename `AspectNotice(mode)` to `Notice(text: String)`. It appears for `ASPECT_NOTICE_MS` (now `NOTICE_MS`) when the favorite state of the channel that was tapped changes, and goes away with the channel.
  - Remove "Görüntü", "Kalite" and "Favori" from the bottom bar.

- [ ] **Step 5: Update SPEC.** §4.1: controls are `Önceki`, `Duraklat`/`Oynat`, `Ses açık`/`Sessiz`, `Kanal Listesi`, `Sonraki`, star, gear, `Geri`. §4.3: one press cycles the shape on TV; touch picks it in the panel.

- [ ] **Step 6: Run `'*TouchScreensTest'`, expect PASS, and commit** (`Move favorite to a star and picture options into one panel`)

### Task 4: Five buttons at the bottom

**Files:**
- Modify: `ui/touch/PlayerScreen.kt`, `SPEC.md` §4.1, `docs/SIDELOAD_CHECKLIST.md`
- Test: `ui/touch/TouchScreensTest.kt`

**Interfaces:**
- Changes: `WideLayoutMinWidth = 500.dp`, `FullLabelsMinWidth = 640.dp`.

- [ ] **Step 1: Write the failing tests** (`player_phone_showsAllControlsInTwoRows` is replaced by the first)

```kotlin
private val bottomButtons = listOf("Önceki", "Duraklat", "Sonraki", "Sesi kapat", "Kanal Listesi")

private fun rowSizes() = bottomButtons
    .map { controls(it).assertIsDisplayed().assertHeightIsAtLeast(56.dp).getUnclippedBoundsInRoot().top }
    .groupBy { it }.values.map { it.size }

@Test
@Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
fun player_phoneUpright_showsThreeAndTwoButtons() {
    showPlayer(PlaybackState.Playing(CHANNEL))
    assertEquals(listOf(3, 2), rowSizes())
}

@Test
@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
fun player_smallPhoneSideways_showsOneRowWithFullLabels() {
    showPlayer(PlaybackState.Playing(CHANNEL))
    assertEquals(listOf(5), rowSizes())
    compose.onNodeWithText("Kanal Listesi").assertIsDisplayed()
}

@Test
@Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
fun player_largeSystemFont_keepsEveryButton() {
    fontScale = 1.5f // showPlayer wraps PlayerScreen in LocalDensity with this scale; default 1f.
    showPlayer(PlaybackState.Playing(CHANNEL))
    assertEquals(listOf(3, 2), rowSizes())
}
```

- [ ] **Step 2: Run `'*TouchScreensTest'`, expect FAIL**
- [ ] **Step 3: Implement.** One row: `Önceki`, `Duraklat`, `Ses açık`, `Kanallar`, `Sonraki`. Two rows: `Önceki`, `Duraklat`, `Sonraki`, below them `Ses açık`, `Kanallar`.
- [ ] **Step 4: Update SPEC §4.1** ("One row from 500dp, otherwise three and two") **and `docs/SIDELOAD_CHECKLIST.md`** §4: the lines on Görüntü, favorite, quality and the sharper-screen section use the new names, plus one line: "Change the shape in the gear panel while a channel plays: no black picture, no restart."
- [ ] **Step 5: Run `'*TouchScreensTest'`, expect PASS, and commit** (`Show five player buttons and larger ones on small phones`)
- [ ] **Step 6: Run `./scripts/qa-gate.sh` once.** Expected last line: `QA gate passed`. Then open the pull request.
