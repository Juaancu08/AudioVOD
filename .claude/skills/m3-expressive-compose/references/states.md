# States: pressed, focused, hovered, dragged, disabled

Added to this skill on 2026-12-08 from m3.material.io, developer.android.com and the material3
1.5.0 sources. Each fact carries its source; *unchecked* means no official source was found.

## State layers

Source: <https://m3.material.io/foundations/interaction/states/state-layers> and
`tokens/StateLayerTokens.kt` in material3 (AndroidX sources).

| State | State layer opacity |
|---|---|
| Hover | 8% |
| Focus | 10% |
| Press | 10% |
| Drag | 16% |

- The state layer uses **the same color as the content** on the container (usually the `on…`
  role): content in `onSecondaryContainer` on `secondaryContainer` → state layer in
  `onSecondaryContainer`.
- Only one state layer at a time. Its size is 40 dp inside a 48 dp touch target.
- **Disabled:** content at 38% opacity, container at **10%** (`FilledButtonTokens`
  `DisabledContainerOpacity = 0.1f`, `DisabledLabelTextOpacity = 0.38f` in 1.5.0). The 12%
  container figure seen in older material docs is *unchecked* for 1.5.0. Disabled components
  can't be focused, pressed or dragged.
  Source: <https://m3.material.io/foundations/interaction/states/applying-states>

## In Compose: ripple and indication

- `MaterialTheme` provides `ripple()` through `LocalIndication`, so any `Modifier.clickable`,
  `toggleable` or `selectable` inside it draws the M3 ripple and state layers with no extra code.
  The ripple color defaults to `LocalContentColor` (`color = Color.Unspecified`).
- `ripple(bounded, radius, color, focusRingShape, enablePressIndication, enableFocusIndication,
  enableHoverIndication, enableDragIndication)` (1.5.0 overload).
- Priority of the settings: `LocalRippleThemeConfiguration` (whole theme) →
  `LocalRippleConfiguration` (a subtree; providing `null` turns ripples off there) → the
  `ripple()` parameters. `RippleConfiguration(color)` / `RippleConfiguration(focus, color)`; the
  `rippleAlpha` forms are deprecated in 1.5.0.
  Sources: <https://developer.android.com/reference/kotlin/androidx/compose/material3/package-summary>,
  <https://developer.android.com/reference/kotlin/androidx/compose/material3/RippleConfiguration>
- Clip before the clickable so the ripple follows the shape:
  `Modifier.clip(shape).clickable { … }`.
- To react to a state yourself: hoist a `MutableInteractionSource` and use
  `collectIsPressedAsState()`, `collectIsFocusedAsState()`, `collectIsHoveredAsState()`,
  `collectIsDraggedAsState()`. A custom `IndicationNodeFactory` returns a `Modifier.Node` that
  implements `DrawModifierNode` and must call `drawContent()`.
  Source: <https://developer.android.com/develop/ui/compose/touch-input/user-interactions/handling-interactions>

## Focus: opacity layer or ring

- **By default material3 1.5.0 shows focus as a 10% state layer, not a ring**:
  `RippleDefaults.ThemeConfiguration = OpacityFocusThemeConfiguration` (`Ripple.kt`, 1.5.0).
- Turn on rings for the whole theme:
  ```kotlin
  CompositionLocalProvider(
      LocalRippleThemeConfiguration provides RippleDefaults.InsetFocusRingThemeConfiguration,
  ) { content() }
  ```
  Default ring: outer stroke 2 dp (inset 0), inner stroke 3 dp (inset 1 dp), colors
  `colorScheme.secondary` (outer) and `colorScheme.onSecondary` (inner), animated with
  `motionScheme.fastSpatialSpec()` in and `fastEffectsSpec()` out. Per use site:
  `RippleConfiguration.Focus.InsetRing(outerStrokeColor, innerStrokeColor)`.
  **Define `secondary` / `onSecondary` in your color scheme** if you turn rings on, or they come
  from the baseline scheme.
  Sources: material3 1.5.0 `Ripple.kt`;
  <https://developer.android.com/reference/kotlin/androidx/compose/material3/RippleThemeConfiguration.Focus.InsetRing>
- m3.material.io describes a "ring-like keyboard focus indicator" but gives no thickness, offset
  or color: those values are *unchecked* on the design side.
- 1.5.0 also adds the `material3-ripple` artifact (replacing `material-ripple`) per the release
  notes: <https://developer.android.com/jetpack/androidx/releases/compose-material3>

## Shape on press (Expressive)

Expressive buttons change shape when pressed (round → squarer): `Button(shapes =
ButtonDefaults.shapes())`, `ButtonDefaults.shapes(shape, pressedShape)`, `shapesFor(height)`,
`IconButtonDefaults.shapes()`, toggle buttons' checked shape. There is **no focused-shape API**:
focus is the state layer or ring above. Source:
<https://developer.android.com/reference/kotlin/androidx/compose/material3/ButtonDefaults>

## Checklist

- [ ] Every clickable thing shows press (ripple) and focus, also custom rows: `clip(shape)` then
      `clickable` / `toggleable` / `selectable` inside the theme.
- [ ] The state layer color is the content color, not a brand color picked by hand.
- [ ] Disabled = 38% content and no interaction; never only grey text that still reacts.
- [ ] If the app can be used with a keyboard, D-pad or switch access, focus is clearly visible
      (rings, or the TV patterns in `tv.md`).
