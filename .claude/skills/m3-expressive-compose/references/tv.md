# Android TV and the D-pad

Added to this skill on 2026-12-08 from developer.android.com and the AndroidX release notes. Each
fact carries its source; *unchecked* means no official source was found.

## Which library

- Google: "Use the TV version of APIs wherever possible". Mobile Compose Material "is not
  optimized" for TV, and mixing the two "can result in unexpected behavior" because each has its
  own `MaterialTheme`. Source: <https://developer.android.com/training/tv/playback/compose>
- `androidx.tv:tv-material` **1.1.0** and `androidx.tv:tv-foundation` **1.0.0** are stable
  (2026-05-06). tv-foundation's TV lazy layouts were removed: use compose-foundation `LazyRow` /
  `LazyColumn`. Source: <https://developer.android.com/jetpack/androidx/releases/tv>
- An official statement on **Material 3 Expressive for TV**: *unchecked* (none found). Treat
  Expressive as a phone and tablet style; on TV take the look (colors, shapes, type) and keep
  TV interaction patterns.
- An app that already draws its own TV components with compose-foundation (no `tv-material`) can
  keep them; follow the focus rules below either way.

## Focus is the whole interaction

Source: <https://developer.android.com/design/ui/tv/guides/styles/focus-system>

- Exactly one element is focused at a time, and it must always be obvious which one.
- Focus indicators: **scale**, **border** (outline with width, inset and color), **glow** (2–32
  dp) and **color** change. Default scales: 1.025, 1.05 and 1.1×.
- tv-material defaults (`ClickableSurfaceDefaults`, 1.1.0): `scale(focusedScale = 1.1f)`, focused
  container `inverseSurface`, no border and no glow by default, shape `MaterialTheme.shapes.medium`.
  Source: <https://developer.android.com/reference/kotlin/androidx/tv/material3/ClickableSurfaceDefaults>
- This skill's advice, not an official rule: avoid touch-only patterns on TV (hover, long-press
  menus as the only way to an action, swipe gestures, toolbars that hide on scroll, dragged
  sliders), and don't build a predictive back animation there: a remote's Back is a key press
  (`EDGE_NONE` in `BackEventCompat`, `predictive-back.md`), with no progress to follow.

## Compose focus APIs

Sources: <https://developer.android.com/develop/ui/compose/touch-input/focus/change-focus-behavior>,
<https://developer.android.com/develop/ui/compose/touch-input/focus/focus-restoration>

- **Initial focus when a screen opens** (otherwise nothing is focused until the user presses a
  key):
  ```kotlin
  val first = remember { FocusRequester() }
  LaunchedEffect(Unit) { first.requestFocus() }
  Button(onClick = …, modifier = Modifier.focusRequester(first)) { … }
  ```
  Never call `requestFocus()` directly in the composable body.
- **Restoring focus** when coming back to a row or list: lazy lists are focus groups, so
  `Modifier.focusRestorer()` is enough; a `Row`/`Column` needs `.focusGroup().focusRestorer()`.
  For the first entry, give a fallback: `focusRestorer(firstItemRequester)`.
- **Navigation containers** (a menu column, a tab row): `focusProperties { onEnter = {
  selectedRequester.requestFocus() } }.focusGroup()` so entering lands on the selected item.
  (Older code uses `enter`/`exit` in `focusProperties`; which release renamed them: *unchecked*.)
- **Across screens**: `FocusRequester.saveFocusedChild()` / `restoreFocusedChild()`.
- `onFocusChanged`, `bringIntoView` details and "focus lost after recomposition": *unchecked*.

## Layout, type and color

- Design at **960×540 dp**; 12 columns of 52 dp with 20 dp gutters. Safe margins: the page gives
  48 dp sides / 27 dp top-bottom and also 58 / 28 (it contradicts itself) and says most modern
  TVs no longer have overscan issues.
  Source: <https://developer.android.com/design/ui/tv/guides/styles/layouts>
- Type: Roboto by default and a 15-style scale based on the M3 tokens; the sp values are only in
  an image (*unchecked*). Source: <https://developer.android.com/design/ui/tv/guides/styles/typography>
- Color: "Build from dark themes, to create cinematic experiences." TV has no wallpaper-based
  dynamic color. Source: <https://developer.android.com/design/ui/tv/guides/styles/color-system>
- No haptics (see `haptics.md`).

## Checklist

- [ ] Every screen and every overlay (player controls, dialogs) puts focus on an element as soon
      as it opens.
- [ ] The focused element is visible at a glance from the sofa: scale plus a light fill or ring.
- [ ] Coming back to a screen, focus returns to where the user left.
- [ ] Every action is reachable with the D-pad and OK; Back closes the topmost thing.
