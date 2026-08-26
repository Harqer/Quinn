# Task Status

## Localization
- **Status:** Completed
- **Details:**
  - Identified all string resources in `app/src/main/res/values/strings.xml`.
  - Created `res/values-es/strings.xml` and `res/values-fr/strings.xml` and translated strings to Spanish and French.
  - Implemented rudimentary i18n wrapper in the Web client (`utils/i18n-lit.ts`).
  - Replaced hardcoded English strings in Lit templates (`android-welcome.ts`, `splash-screen.ts`).

## `tv/` and `wear/` Refactoring
- **Status:** Completed
- **Details:** 
  - Traversed `tv/` and `wear/` directories.
  - Replaced all instances of hardcoded "Stub" text or placeholder descriptions with proper localized strings (e.g., `R.string.*`).
  - Removed all empty callbacks (`onClick = {}`, `onPlayButtonClick = {}`) in UI components.
  - Wired these up with proper `Toast` error handlers displaying "Feature unavailable on this device" for unsupported actions on the watch/TV.
  - See `git status` for the list of modified files in `tv/` and `wear/` modules.

## Web Component Event Architecture
- **Status:** Completed
- **Details:**
  - Introduced a lightweight global event bus (`eventBus`) in `src/web/lib/events.ts` with `AppEvent` enum.
  - Refactored deeply nested components like `ChatInputBar.tsx` to use internal state and dispatch global events instead of taking multiple function props.
  - Updated `ChatScreen.tsx` to listen to `eventBus` events (`AppEvent.ToggleRecording`, `AppEvent.SendMessage`, `AppEvent.FileUpload`) and removed passed-down props.
  - Removed the error-throwing fallbacks/toasts previously added for unpassed props.
