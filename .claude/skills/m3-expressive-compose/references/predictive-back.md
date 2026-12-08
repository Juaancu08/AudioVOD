# Predictive back

Added to this skill on 2026-12-08 from official Android documentation and the AndroidX sources.
Each fact carries its source. Anything marked *unchecked* was not found in an official source.

## The system part

- Apps that **target Android 16 (API 36)** and run on Android 16+ get the system back animations
  (back-to-home, cross-task, cross-activity) by default; `onBackPressed` is not called and
  `KEYCODE_BACK` is not dispatched. Temporary opt-out: `android:enableOnBackInvokedCallback="false"`
  on `<application>` or `<activity>`.
  Source: <https://developer.android.com/about/versions/16/behavior-changes-16>
- On Android 15 the system animations show for opted-in apps without the developer option; on
  Android 13 and 14 they still need it. With the flag set to `false` the system animation is off
  and `OnBackInvokedCallback` is ignored, but `OnBackPressedCallback` (and so Compose's handlers)
  still runs.
  Source: <https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture>
- **Don't intercept back on the root screen.** Intercepting it disables back-to-home. When every
  callback is disabled at the root destination, the system plays back-to-home, cross-activity or
  cross-task. Android 16 adds `PRIORITY_SYSTEM_NAVIGATION_OBSERVER` to observe back without
  consuming it. Source: same page.

## `PredictiveBackHandler` (Compose)

```kotlin
// androidx.activity:activity-compose (1.8.0+), package androidx.activity.compose
@Composable
fun PredictiveBackHandler(
    enabled: Boolean = true,
    onBack: suspend (progress: Flow<BackEventCompat>) -> Unit,
)
```

Source: <https://developer.android.com/reference/kotlin/androidx/activity/compose/PredictiveBackHandler.composable>

- The lambda starts when the gesture starts. Collect the flow for progress; code after
  `collect` runs when the gesture **completes**. A **cancelled** gesture throws
  `CancellationException`: catch it, animate back, and rethrow; clean up in `finally`.
- When several handlers are enabled, the one composed **last** wins.
- Call the handler unconditionally and switch it with `enabled`, not inside an `if`.
- Known issue: a gesture that starts in the same frame `enabled` turns false may still reach the
  handler (b/375343407).
- Since activity 1.12 the handler stays registered for the lifecycle and is enabled while the
  owner is at least STARTED.
- `BackHandler(enabled) { … }` is the same thing without progress (for "close the search field",
  "close the menu").

`BackEventCompat` (`androidx.activity:activity` 1.8.0+): `progress` (0..1), `swipeEdge`
(`EDGE_LEFT = 0`, `EDGE_RIGHT = 1`, `EDGE_NONE = 2` for 3-button or hardware back), `touchX`,
`touchY`, `frameTimeMillis` (1.11.0+).
Source: <https://developer.android.com/reference/kotlin/androidx/activity/BackEventCompat>

```kotlin
// Shape of an in-app predictive back (pattern from the PredictiveBackHandler reference sample).
PredictiveBackHandler(enabled = canGoBack) { events ->
    try {
        events.collect { progress.snapTo(it.progress) }   // follow the finger
        onBack()                                           // completed
    } catch (e: CancellationException) {
        progress.animateTo(0f)                             // released early: go back to rest
        throw e
    }
}
```

## What the animation should look like

From the Android design guide for predictive back
(<https://developer.android.com/design/ui/mobile/guides/patterns/predictive-back>):

- **Full-screen surfaces:** the leaving screen scales 100% → 90%, the entering one 110% → 100%.
  Fade-through threshold at 35% progress: the leaving screen is fully faded there and the
  entering one starts fading in. Commit interpolator `(0.1, 0.1, 0, 1)` (matches SystemUI). On
  cancel, everything scales back to its original state.
- **Shared-element surfaces:** scale to 90%; X shift = (screen width / 20 − 8) dp, Y shift =
  (available height / 20 − 8) dp, keeping an 8 dp margin from the edge. Don't feed raw progress
  into the animation: pass it through `PathInterpolator(0f, 0f, 0f, 1f)` (standard decelerate).
  A slight overshoot on commit is allowed. The same page says this shared-element pattern doesn't
  work with Navigation Compose: there, skip the 90% scale.
- Rounded corners while dragging: *unchecked* (no official page found that specifies them).

## Components that do it for you (material3 1.3.0+)

`SearchBar`, `ModalBottomSheet`, `ModalDrawerSheet` / `DismissibleDrawerSheet` and
`ModalNavigationDrawer` / `DismissibleNavigationDrawer`. The sheet and search bar animate on their
own; the drawers need `drawerState` passed to the sheet content.
Source: <https://developer.android.com/develop/ui/compose/system/predictive-back-setup>.
In material3 1.5.0, `WideNavigationRail` (modal) also handles back (`PredictiveBack` code in its
sources; checked 2026-12-08).

## With navigation libraries

- **Navigation Compose 2.8.0+** supports predictive back through `SeekableTransitionState`.
  **2.10.0** adds a `NavHost` overload with `predictivePopEnterTransition` /
  `predictivePopExitTransition`. By default Navigation Compose cross-fades on back. Example from
  the docs: `popExitTransition = { scaleOut(targetScale = 0.9f, transformOrigin = TransformOrigin(0.5f, 0.5f)) }`,
  `popEnterTransition = { EnterTransition.None }`.
  Sources: <https://developer.android.com/jetpack/androidx/releases/navigation>,
  <https://developer.android.com/develop/ui/compose/system/predictive-back-setup>
- **Navigation 3:** all versions support predictive back. `NavDisplay` takes `transitionSpec`,
  `popTransitionSpec` and `predictivePopTransitionSpec`; per-entry overrides via the metadata keys
  `NavDisplay.TransitionKey`, `PopTransitionKey`, `PredictivePopTransitionKey`.
  Source: <https://developer.android.com/guide/navigation/navigation-3/animate-destinations>
- Hand-made screen stacks (`AnimatedContent` over a list of keys): drive the drag yourself from
  `PredictiveBackHandler` progress with `graphicsLayer` (scale, translation), or seek a
  `SeekableTransitionState` (see `transitions.md`).

## Checklist

- [ ] Every in-app screen above the first one follows the finger and returns if released early.
- [ ] The root screen does **not** intercept back (the system back-to-home plays).
- [ ] Anything open inside a screen (search field, menu, sheet) closes on back before the screen
      does: its own `BackHandler`, composed after the screen's handler, or the screen's handler
      disabled while it is open.
- [ ] Reduced motion: see `accessibility.md`.
