# Accessibility and reduced motion

Added to this skill on 2026-12-08 from developer.android.com, m3.material.io and the AndroidX
sources. Each fact carries its source; *unchecked* means no official source was found or the page
couldn't be read in full.

## Touch targets

Source: <https://developer.android.com/develop/ui/compose/accessibility/api-defaults>

- At least **48 dp** for anything you can tap. `Checkbox`, `RadioButton`, `Switch`, `Slider` and
  `Surface` reserve it only when they are interactive, **not** when `onCheckedChange = null`.
- For a row with a control, the recommended pattern is: the control's callback `null`, and
  `Modifier.toggleable(value, role = Role.Switch /* or Checkbox */, onValueChange = …)` (or
  `selectable(…, role = Role.RadioButton)`) on the whole row. One target, one announcement.
- `Modifier.minimumInteractiveComponentSize()` reserves 48 dp of layout; put it **before** any
  size modifier. `LocalMinimumInteractiveComponentSize` (default 48 dp, material3) changes it;
  `0.dp` turns it off. `LocalMinimumInteractiveComponentEnforcement` is deprecated.
  Source: material3 `InteractiveComponentSize.kt`.

## Contrast and text size

Source: <https://developer.android.com/design/ui/mobile/guides/foundations/accessibility>

- Text against its background: at least **4.5:1**. Surfaces and non-text elements (icons,
  borders, the track of a switch): at least **3:1**. Body text no smaller than 12 sp.
- m3.material.io's color-contrast page states the WCAG values (4.5:1 small text, 3:1 large text);
  its exact wording is *unchecked* (page renders only with JavaScript).
- Stick to `on…` role pairs; measure any custom color.

## Font scaling

Source: <https://developer.android.com/about/versions/14/features#non-linear-font-scaling>

- Android 14 scales fonts up to **200%** on a nonlinear curve. Use `sp` for text and line height,
  never for padding or sizes. Don't compute with `fontScale` yourself; use
  `TypedValue.applyDimension()` / `deriveDimension()` if you must convert.
- Test every screen at 200%: rows grow (`heightIn(min = …)`, never fixed heights), long labels wrap.

## Semantics

Sources: <https://developer.android.com/develop/ui/compose/accessibility/semantics>,
<https://developer.android.com/develop/ui/compose/accessibility/traversal>

- `contentDescription`: a localized string for icon-only buttons and meaningful images; `null`
  for decoration (and for icons next to a text that already says it).
- `Modifier.semantics { heading() }` on section and screen titles.
- `stateDescription` for custom state wording; `Role` (`Switch`, `Checkbox`, `RadioButton`,
  `Button`, `Tab`…) on custom clickables. `clickable` / `toggleable` merge their children.
- `clickable(onClickLabel = …)`, `combinedClickable(onLongClickLabel = …)` say what will happen.
- `liveRegion = LiveRegionMode.Polite` for status text that changes on its own (connection state,
  download progress); `Assertive` rarely. Also `paneTitle`, `error(…)`, `customActions`,
  `clearAndSetSemantics {}`.
- Reading order: `isTraversalGroup = true` on the parent (already true on scroll containers and
  Material surfaces) and `traversalIndex` on children (lower first).
- Don't show state by motion or color alone (from `SKILL.md`): a switch has its thumb position
  and check icon, an error has text.

## Testing

- Compose 1.8.0+: add `ui-test-junit4-accessibility`, call
  `composeTestRule.enableAccessibilityChecks()`, then perform an action or
  `onRoot().tryPerformAccessibilityChecks()`. It checks labels, contrast, touch-target size and
  traversal order. Source: <https://developer.android.com/develop/ui/compose/accessibility/testing>
- By hand: TalkBack, Switch Access, Voice Access, Android Studio's Compose UI Check in previews,
  Accessibility Scanner. Source: <https://developer.android.com/guide/topics/ui/accessibility/testing>

## Reduced motion

- Android's "Remove animations" sets `Settings.Global.ANIMATOR_DURATION_SCALE` to 0. Compose reads
  and watches it and passes it as `MotionDurationScale` in the coroutine context (Compose
  Animation 1.2.0+). Sources: `WindowRecomposer.android.kt` in AndroidX;
  <https://developer.android.com/jetpack/androidx/releases/compose-animation>
- At scale 0, **finite** animations (`animate*AsState`, `Animatable`, springs, `AnimatedContent`,
  `AnimatedVisibility`) jump to their end; **infinite** transitions freeze on their target until
  the scale is above 0 again. So springs and transitions respect the setting with no extra code.
  Sources: `SuspendAnimation.kt`, `InfiniteTransition.kt` in compose/animation-core.
- What does **not** follow it: anything you drive yourself frame by frame, and gesture-driven
  motion (predictive back progress follows the finger; that's fine, it's the user's own movement).
  Don't write custom animation loops that bypass `MotionDurationScale`.
- **There is no `LocalReduceMotion` on phones.** It exists only in Wear Compose
  (<https://developer.android.com/jetpack/androidx/releases/wear-compose>). To offer a calmer
  version (not just no animation), read `ValueAnimator.areAnimatorsEnabled()` (false when the
  scale is 0 or Battery Saver is on), `ValueAnimator.getDurationScale()` and
  `registerDurationScaleChangeListener(…)`.
  Source: <https://developer.android.com/reference/android/animation/ValueAnimator>.
  An `AccessibilityManager` API for reduced motion: *unchecked* (none found).
- Material guidance (from m3.material.io, wording *unchecked*): under reduced motion use subtle
  fades instead of big slides or scaling, and turn off decorative effects such as parallax, shape
  morphing and carousel item expansion.
  <https://m3.material.io/styles/motion/transitions/applying-transitions>

## Checklist

- [ ] Targets ≥ 48 dp; rows with a switch are one toggleable target.
- [ ] Text ≥ 4.5:1, icons and control tracks ≥ 3:1.
- [ ] Every screen works at font scale 200%.
- [ ] Icon-only buttons and meaningful images have descriptions in the app's language;
      titles are headings; changing status text is a live region.
- [ ] With "Remove animations" on, nothing moves and nothing is lost.
