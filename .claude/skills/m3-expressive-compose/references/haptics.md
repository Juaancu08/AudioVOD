# Haptics

Added to this skill on 2026-12-08 from developer.android.com, source.android.com and the AndroidX
sources. Each fact carries its source; *unchecked* means no official source was found.

## Principles

Source: <https://developer.android.com/develop/ui/views/haptics/haptics-principles>

- Prefer **clear** and **rich** haptics over **buzzy** ones. Match strength to how important and
  how frequent the event is: frequent events (scrolling, moving a text handle) very subtle.
- Be consistent with the system and within the app: the same action always feels the same.
- "Given the choice of buzzy haptics or no haptics for touch feedback, choose no haptics."
- Use a predefined action constant whenever one fits; the platform supplies fallbacks per device.
- Don't use one-shot vibrations for UI feedback (`VibrationEffect.createOneShot`,
  `Vibrator.vibrate(long)`, waveforms). They need the `VIBRATE` permission and feel buzzy.
  Source: <https://developer.android.com/develop/ui/views/haptics/haptic-feedback>
- All haptic feedback methods respect the user's touch-feedback setting. Since Android 13 only
  privileged apps can ignore it (`FLAG_IGNORE_GLOBAL_SETTING` deprecated in API 33).
  Source: <https://developer.android.com/reference/android/view/HapticFeedbackConstants>

## In Compose

```kotlin
val haptics = LocalHapticFeedback.current
haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
```

On Android this maps each type to `HapticFeedbackConstantsCompat` and calls
`ViewCompat.performHapticFeedback`, so it needs no permission and follows the user setting.
Source: `PlatformHapticFeedback.android.kt` in AndroidX (compose/ui).

| `HapticFeedbackType` | Since Compose UI | For |
|---|---|---|
| `LongPress` | 1.0.0 | A long press that opens something |
| `TextHandleMove` | 1.0.0 | Moving a text selection handle |
| `Confirm` | 1.8.0 | An action completed (saved, sent) |
| `Reject` | 1.8.0 | An action refused (invalid input) |
| `ToggleOn` / `ToggleOff` | 1.8.0 | A switch or toggle turning on / off |
| `SegmentTick` | 1.8.0 | A stepped slider or picker crossing a step |
| `SegmentFrequentTick` | 1.8.0 | Very frequent steps (may do nothing on weak motors) |
| `ContextClick` | 1.8.0 | Opening a context menu |
| `GestureEnd` | 1.8.0 | A gesture finished (e.g. a swipe committed) |
| `GestureThresholdActivate` | 1.8.0 | A drag crossing the point where releasing will act |
| `VirtualKey` | 1.8.0 | A virtual key press |
| `KeyboardTap` | 1.9.0 | A keyboard key |

Source: <https://developer.android.com/reference/kotlin/androidx/compose/ui/hapticfeedback/HapticFeedbackType>.
There is no Compose type for `GESTURE_START`, `GESTURE_THRESHOLD_DEACTIVATE`, `DRAG_START`,
`CLOCK_TICK`, `KEYBOARD_PRESS/RELEASE` or `VIRTUAL_KEY_RELEASE` (use the View constant through
`LocalView.current.performHapticFeedback(…)` if one is really needed). The platform constants
`TOGGLE_ON/OFF`, `SEGMENT_TICK` and others are API 34; `CONFIRM`, `REJECT`, `GESTURE_START/END`
API 30: on older Android the Compat layer falls back or does nothing.

## Material components don't vibrate on their own

In material3 1.5.0 `Switch`, `Slider`, `Checkbox`, chips and the rest make **no** haptic calls;
the only one is the time picker's text input (`Reject` on an error). Add your own:
`ToggleOn`/`ToggleOff` on switches, `SegmentTick` on stepped sliders, `Confirm`/`Reject` on
important actions. `Modifier.combinedClickable` performs `LongPress` on a long click by default
(`hapticFeedbackEnabled = true`).
Sources: material3 1.5.0 sources (only `TimePicker.android.kt` uses haptics, checked
2026-12-08); `Clickable.kt` in compose/foundation.

## TV and other devices without a motor

Haptics requirements in the CDD (§7.10) are for hand-held or worn devices; a device without a
haptic actuator must return `false` from `Vibrator.hasVibrator()`, and the Television section has
no haptics requirement. Source: <https://source.android.com/docs/compatibility/14/android-14-cdd>.
What `performHapticFeedback` does on such a device is not stated in the docs read (*unchecked*);
it returns a Boolean and is not documented to throw, so shared code calls it without a check. Never use
haptics as the only signal of anything.

## Checklist

- [ ] Switches give `ToggleOn` / `ToggleOff`; important completions `Confirm`; refusals `Reject`.
- [ ] No haptics on scrolling, plain navigation taps or anything frequent.
- [ ] No `Vibrator` / `VibrationEffect` for UI feedback.
