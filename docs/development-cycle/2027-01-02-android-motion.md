# NOVA Android — chat motion update (2027-01-02)

## Scope
Implement lightweight native Compose animations in the Android client. No React/Framer Motion dependency is relevant to the Android app.

## Changes
- Chat messages use tuned LazyColumn item fade-in/fade-out and spring placement animations.
- Typing presence switches with a short crossfade and animated three-dot indicator.
- Reaction count changes animate with fade/scale.
- Chat list items use tuned placement and fade transitions.
- Root stage and navigation transitions shortened to roughly 180–240 ms with easing.
- Existing Material 3 bottom sheets/dialogs remain responsible for modal transitions.
- Uses Compose animation already present in the project; no new dependencies.
- Existing reverse-layout chat list remains in place; no manual scroll calls were added, so input focus and list scroll behavior are not overridden.

## Files
- `NOVA/app/src/main/java/com/nova/messenger/ui/ChatScreen.kt`
- `NOVA/app/src/main/java/com/nova/messenger/ui/ChatsTab.kt`
- `NOVA/app/src/main/java/com/nova/messenger/ui/Root.kt`

## Validation
- Source changes were applied on `feature/android-chat-motion`, branched from `nova-2.5.0`.
- Android build has not yet been run; compile and runtime smoothness must be confirmed by CI and device testing.
- No production release or deployment was performed.
