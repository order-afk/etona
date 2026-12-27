# Touch Fullscreen Button Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A `Tam ekran` / `Küçült` button in the lower right corner of the picture that turns the touch player sideways, also with the rotation locked.

**Architecture:** `PlayerScreen` holds one saved flag, `enlarged`. A small effect turns it into the activity's requested orientation and gives it back on leaving. A pure function works out where the picture ends, so the button can stand on it.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Robolectric with Compose UI tests.

**Spec:** `docs/superpowers/specs/2026-12-27-touch-fullscreen-button-design.md`

**Path in the repo:** `docs/superpowers/plans/2026-12-27-touch-fullscreen-button-plan.md`

## Global Constraints

- The bottom bar, the star, the gear and the TV UI do not change.
- The button is at least 56dp high and has a text. Strings are plain Turkish in `strings.xml`.
- `PlayerView` stays one stable instance; turning never restarts playback.
- No new dependency, permission or stored setting. `targetSdk` stays 35. The manifest does not change.
- Paths below are relative to `app/src/main/java/com/orderafk/sadetv/` and `app/src/test/java/com/orderafk/sadetv/`.
- No version bump. `README.md` is redone separately; leave it alone.

## Review Focus

1. The user leaves the player while enlarged: the home screen must not stay sideways. (Task 2)
2. A panel is open while enlarged: Back closes the panel only. (Task 2)
3. Small phone with a large system font: the bottom bar grows, and the button stays above it. (Task 2)
4. The process is restored while enlarged: `enlarged` is saved, so the picture is sideways and `Küçült` is there. (Task 2)
5. Split screen: no button that does nothing. (Task 2)

---

### Task 1: Where the picture ends, and turning the window

**Files:**
- Create: `ui/touch/FullscreenButton.kt`, `res/drawable/ic_fullscreen.xml`, `res/drawable/ic_fullscreen_exit.xml`
- Modify: `ui/PlayerEffects.kt`, `res/values/strings.xml`
- Test: create `ui/touch/FullscreenButtonTest.kt` (plain JUnit)

**Interfaces:**
- Produces:
  - `internal fun pictureBottomGap(width: Int, height: Int, fit: Boolean): Int` in `FullscreenButton.kt`: how much of the window lies below a centered 16:9 picture; 0 if the shape is not `FIT` or the picture reaches the bottom
  - `@Composable internal fun FullscreenButton(enlarged: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier)`
  - `@Composable internal fun LandscapeEffect(active: Boolean)` in `PlayerEffects.kt`: requests `SCREEN_ORIENTATION_SENSOR_LANDSCAPE` while active, otherwise and on leaving the composition `SCREEN_ORIENTATION_UNSPECIFIED`

- [ ] **Step 1: Write the failing test**

```kotlin
class FullscreenButtonTest {
    @Test
    fun gap_isWhatACenteredPictureLeavesFree() {
        assertEquals(315, pictureBottomGap(393, 851, fit = true))
        assertEquals(219, pictureBottomGap(360, 640, fit = true))
        assertEquals(40, pictureBottomGap(1280, 800, fit = true))
        assertEquals("reaches the bottom", 0, pictureBottomGap(640, 360, fit = true))
        assertEquals("wider than the picture", 0, pictureBottomGap(851, 393, fit = true))
        assertEquals("fills the window", 0, pictureBottomGap(393, 851, fit = false))
    }
}
```

- [ ] **Step 2: Run `./gradlew testDebugUnitTest --tests '*FullscreenButtonTest'`, expect a compile error**
- [ ] **Step 3: Implement**
  - Strings: `fullscreen` "Tam ekran", `fullscreen_exit` "Küçült".
  - Icons in the format of `ic_back.xml` (24dp, white fill, without `autoMirrored`):
    - `ic_fullscreen`: `M7,14H5v5h5v-2H7v-3zM5,10h2V7h3V5H5v5zM17,17h-3v2h5v-5h-2v3zM14,5v2h3v3h2V5h-5z`
    - `ic_fullscreen_exit`: `M5,16h3v3h2v-5H5v2zM8,8H5v2h5V5H8v3zM14,19h2v-3h3v-2h-5v5zM16,8V5h-2v5h5V8h-3z`
  - `FullscreenButton`: the look of the `Geri` button in `TopOverlay` (28dp icon, `titleMedium`, `surfaceVariant`, white), with the 1dp `outlineVariant` border of `ControlButton`.
- [ ] **Step 4: Run the test, expect PASS, and commit** (`Add the parts of a fullscreen button`)

### Task 2: The button on the picture

**Files:**
- Modify: `ui/touch/PlayerScreen.kt`, `SPEC.md` §4.1, `docs/SIDELOAD_CHECKLIST.md` §4
- Test: `ui/touch/TouchScreensTest.kt`

**Interfaces:**
- Consumes: everything Task 1 produces.
- Changes: `BottomOverlay` takes a `modifier`, as `TopOverlay` does, so that its height can be measured.

- [ ] **Step 1: Add the helpers.** `private var playerShown by mutableStateOf(true)`; `showPlayer` composes `PlayerScreen` only while it is true.

```kotlin
private fun orientation() = compose.activity.requestedOrientation
private fun enlarge() { compose.onNodeWithText("Tam ekran").performClick() }
```

- [ ] **Step 2: Write the failing tests**

```kotlin
@Test
@Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
fun fullscreen_buttonStandsInTheCornerOfThePicture() {
    showPlayer(PlaybackState.Playing(CHANNEL))
    val screen = compose.onRoot().getUnclippedBoundsInRoot()
    val pictureHeight = screen.width * 9f / 16f
    val button = compose.onNodeWithText("Tam ekran").assertIsDisplayed().assertHeightIsAtLeast(56.dp)
        .getUnclippedBoundsInRoot()
    assertTrue("On the picture", button.top > (screen.height - pictureHeight) / 2)
    assertTrue("On the picture", button.bottom < (screen.height + pictureHeight) / 2)
    assertEquals(12f, (screen.right - button.right).value, 1f)
    tapVideo()
    compose.onNodeWithText("Tam ekran").assertDoesNotExist() // With the other controls.
}

@Test
@Config(qualifiers = "w360dp-h640dp-port-xhdpi")
fun fullscreen_buttonStaysAboveTheBottomBar() {
    fontScale = 1.5f
    aspect = AspectMode.ZOOM // The picture reaches the bottom of the window.
    showPlayer(PlaybackState.Playing(CHANNEL))
    val button = compose.onNodeWithText("Tam ekran").assertIsDisplayed().getUnclippedBoundsInRoot()
    assertTrue(button.bottom <= controls("Önceki").getUnclippedBoundsInRoot().top)
}

@Test
@Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
fun fullscreen_turnsThePictureAndBackAgain() {
    showPlayer(PlaybackState.Playing(CHANNEL))
    assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, orientation())
    val waysBack = listOf(
        { compose.onNodeWithText("Küçült").performClick(); Unit },
        { compose.onNodeWithText("Geri").performClick(); Unit },
        { pressBack() },
    )
    for (back in waysBack) {
        enlarge()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, orientation())
        back()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, orientation())
        assertFalse("Still in the player", "exit" in events)
    }
    pressBack()
    assertEquals(listOf("exit"), events)
}

@Test
@Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
fun fullscreen_backClosesThePanelFirst() {
    showPlayer(PlaybackState.Playing(CHANNEL))
    enlarge()
    controls("Görüntü ve kalite").performClick()
    pressBack()
    compose.onNodeWithText("Kapat").assertDoesNotExist()
    assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, orientation())
}

@Test
@Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
fun fullscreen_staysAcrossChannelsAndEndsWithThePlayer() {
    showPlayer(PlaybackState.Playing(CHANNEL))
    enlarge()
    current = channels[2]
    playback = PlaybackState.Paused(CHANNEL)
    compose.waitForIdle()
    playback = PlaybackState.Playing(CHANNEL)
    compose.waitForIdle()
    compose.onNodeWithText("Küçült").assertIsDisplayed()
    assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, orientation())
    playerShown = false
    compose.waitForIdle()
    assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, orientation())
}

@Test
@Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
fun fullscreen_isOfferedOnlyWithAPictureOnAir() {
    showPlayer(PlaybackState.Playing(CHANNEL))
    val without = listOf(
        PlaybackState.Idle,
        PlaybackState.Connecting(CHANNEL),
        PlaybackState.Retrying(CHANNEL),
        PlaybackState.Paused(CHANNEL),
        PlaybackState.Failed(CHANNEL, FailureReason.OFFLINE, listOf(PlaybackAction.RETRY)),
    )
    for (state in without) {
        playback = state
        compose.waitForIdle()
        compose.onNodeWithText("Tam ekran").assertDoesNotExist()
    }
    playback = PlaybackState.Rebuffering(CHANNEL)
    compose.waitForIdle()
    compose.onNodeWithText("Tam ekran").assertIsDisplayed()
}

@Test
@Config(qualifiers = "w640dp-h360dp-land-xhdpi")
fun fullscreen_isNotOfferedSideways() {
    showPlayer(PlaybackState.Playing(CHANNEL))
    controls("Önceki").assertIsDisplayed()
    compose.onNodeWithText("Tam ekran").assertDoesNotExist()
    compose.onNodeWithText("Küçült").assertDoesNotExist()
}

@Test
@Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
fun fullscreen_isNotOfferedInSplitScreen() {
    shadowOf(compose.activity).setInMultiWindowMode(true)
    showPlayer(PlaybackState.Playing(CHANNEL))
    controls("Önceki").assertIsDisplayed()
    compose.onNodeWithText("Tam ekran").assertDoesNotExist()
}
```

These tests assume that Robolectric keeps the window upright after a request. If it turns the window, set the qualifiers back to upright after each way back; the assertions stay.

- [ ] **Step 3: Run `'*TouchScreensTest'`, expect FAIL**
- [ ] **Step 4: Implement in `PlayerScreen`**
  - `var enlarged by rememberSaveable { mutableStateOf(false) }` and `LandscapeEffect(enlarged)`.
  - One way back for `BackHandler` and for `Geri` in the top bar: open panel, then `enlarged`, then `actions.onExit()`.
  - The button is drawn after the two bars and before `StatusMessage`, if the controls are shown, the state is `Playing` or `Rebuffering`, the activity is not in multi-window mode, and either `enlarged` or the window is higher than wide. A tap counts as an interaction for `AutoHideEffect`.
  - Place: bottom end, 12dp from the right inside the horizontal safe drawing area, and `max(pictureBottomGap(…), height of the bottom bar) + 12dp` from the bottom. It is drawn once the bar has been measured, so that it does not jump.
- [ ] **Step 5: Update SPEC §4.1** with the table "When it is there" and the behavior of the design, and the reason why `targetSdk` 36 would break it on tablets. **Checklist §4:**
  - "Held upright, `Tam ekran` on the picture turns it sideways, also with the rotation locked: no black picture, no restart."
  - "`Küçült` or **Geri** turns it back, a second Geri leaves the channel, and the home screen is upright again."
- [ ] **Step 6: Run `'*TouchScreensTest'`, expect PASS, and commit** (`Offer a fullscreen button on the picture`)
- [ ] **Step 7: Run `./scripts/qa-gate.sh` once.** Expected last line: `QA gate passed`. Then open the pull request.
