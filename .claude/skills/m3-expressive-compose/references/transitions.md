# Screen transitions

Added to this skill on 2026-12-08 from m3.material.io, developer.android.com and the AndroidX
release notes. Each fact carries its source; *unchecked* means no official source was found.

## Springs inside a screen, easing between screens

This is the one place where the Material guidance is **not** "springs everywhere":

- The transition patterns page says: "M3 transitions use the legacy easing and duration system.
  They'll eventually be updated to use the motion physics system."
  Source: <https://m3.material.io/styles/motion/transitions/transition-patterns>
- The easing tokens page: components use the spring physics system, while "the easing and
  duration system is still used for transitions".
  Source: <https://m3.material.io/styles/motion/easing-and-duration/tokens-specs>
- "Common transitions should not use overt style effects like bouncy springs."
  Source: <https://m3.material.io/styles/motion/transitions/applying-transitions>
- The motion physics page says springs are replacing the previous system, that the slow spring
  is for full-screen animations, and that a custom `MotionScheme` applies to "components and
  transitions". Source: <https://m3.material.io/styles/motion/overview/how-it-works>

So: for screen-to-screen transitions use **easing + duration**. If you use springs anyway,
pick one that doesn't overshoot (this skill's reading of "no bouncy springs", not a published
value): the expressive spatial springs (damping 0.6–0.8, `motion.md`) do overshoot. For
everything inside a screen, use `MaterialTheme.motionScheme` (`motion.md`).

Easing and duration tokens (source: tokens-specs page above):

| Token | Value |
|---|---|
| Emphasized decelerate (things entering) | `CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)` |
| Emphasized accelerate (things leaving) | `CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)` |
| Standard | `(0.2, 0, 0, 1)` |
| Standard decelerate | `(0, 0, 0, 1)` |
| Standard accelerate | `(0.3, 0, 1, 1)` |
| Durations | short 50–200 ms · medium 250–400 ms · long 450–600 ms · extra long 700–1000 ms |

The page's example: a card expanding to full screen in 500 ms with emphasized easing. Exact
durations per pattern: *unchecked* (the pattern pages give none).

## The six patterns

Source: <https://m3.material.io/styles/motion/transitions/transition-patterns> and
<https://m3.material.io/styles/motion/transitions/applying-transitions>

| Pattern | When | How |
|---|---|---|
| Container transform | A card, list item, FAB or search field opens into a screen | The container grows into the new screen. The most expressive; keep it for hero moments and shallow hierarchies |
| Forward and backward | Going deeper and coming back (list → detail, settings → sub-page) | On Android, a slide combined with a fade. Use the platform defaults |
| Lateral | Between siblings: tabs, carousel pages | Slide, no fade. Not for top-level destinations |
| Top level | Switching destinations in a navigation bar, rail or drawer | Fade through: fully fade out, then fade in |
| Enter and exit | Components appearing (menus, dialogs, sheets) | Expand and collapse along an axis; avoid scale |
| Skeleton loaders | Content arriving | Placeholder shapes that fade into the content |

Under reduced motion: subtle fades, no parallax, no shape morphing (applying-transitions page).

## Compose APIs

- **`AnimatedContent(targetState, transitionSpec = { enter togetherWith exit })`** for switching
  whole screens in a hand-made stack; set `targetContentZIndex` so the new screen draws on top
  going forward and under going back. `AnimatedVisibility` for parts of a screen.
- **Navigation Compose `NavHost`**: `enterTransition`, `exitTransition`, `popEnterTransition`,
  `popExitTransition` (setting only enter/exit applies them to pop too), and in 2.10.0+
  `predictivePopEnterTransition` / `predictivePopExitTransition`. The default specs
  (`DefaultNavTransitions`) are not documented: *unchecked*.
  Source: <https://developer.android.com/reference/kotlin/androidx/navigation/compose/NavHost.composable>
- **Shared elements** (`SharedTransitionLayout`, added in compose-animation 1.7.0, **stable since
  1.10.0**; current stable 1.13.1):
  - `Modifier.sharedElement(rememberSharedContentState(key), animatedVisibilityScope)`: the same
    content on both screens (an image, an avatar).
  - `Modifier.sharedBounds(…, resizeMode = ResizeMode.scaleToBounds())`: visually different
    content in the same container, which is how you build a container transform. Preferred for
    `Text`.
  - Modifier order matters. With Navigation 2 the scope is `this@composable`; with Navigation 3,
    `LocalNavAnimatedContentScope.current`.
  - Limits: no automatic shape morph, `ContentScale` is not animated, nothing that wraps an
    `AndroidView` (dialogs, `ModalBottomSheet`).
  - Default `boundsTransform` spec: *unchecked*.
  Sources: <https://developer.android.com/jetpack/androidx/releases/compose-animation>,
  <https://developer.android.com/develop/ui/compose/animation/shared-elements>
- **`SeekableTransitionState`** (animation-core 1.6.0+): `seekTo(fraction, targetState)`,
  `animateTo(targetState, animationSpec)`, `snapTo(targetState)`, `fraction`; use it with
  `rememberTransition(state)` to drive a transition from predictive back progress. In
  compose-animation **1.14.0-alpha01** `animateTo` went behind an experimental flag (not in
  1.13.x stable).
  Source: <https://developer.android.com/reference/kotlin/androidx/compose/animation/core/SeekableTransitionState>

```kotlin
// Forward and backward in a hand-made stack, with the Material easing tokens.
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

fun forward(): ContentTransform =
    (slideInHorizontally(tween(400, easing = EmphasizedDecelerate)) { it } + fadeIn(tween(200)))
        .togetherWith(slideOutHorizontally(tween(200, easing = EmphasizedAccelerate)) { -it / 4 } + fadeOut(tween(100)))
        .apply { targetContentZIndex = 1f }
```

The durations in this example are picked from the token ranges above, not taken from a
published per-pattern spec.

## Checklist

- [ ] Each change of screen uses one of the six patterns, the same one everywhere for the same
      kind of move.
- [ ] Screen transitions don't bounce.
- [ ] Back plays the forward transition in reverse, and predictive back can scrub it
      (`predictive-back.md`).
- [ ] Reduced motion keeps only fades (`accessibility.md`).
