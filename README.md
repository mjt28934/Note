# Pocket Notes

A local-first Android notetaker. Everything stays in the app's private SQLite database: no account, no network, no telemetry.

## What's in 0.5

### Writing
- Markdown editor with a formatting bar: bold, italic, underline, strikethrough, highlight, inline code, H1–H3, bullet and numbered lists, checklists, quotes, horizontal rules.
- Live preview with tappable checkboxes that write back to the note.
- Autosave after a short pause, plus a flush on exit so the last edits, tags and folder changes are never lost.
- Undo / redo, word count, character count, reading time, checklist progress, last-edited time.
- Title and body autofocus flow, keyboard-aware layout, badge for save state.

### Organising
- Folders with nesting, tags, pin, favorite, archive, trash with restore and permanent delete.
- Multi-select on the home screen for bulk pin, move, archive and delete.
- Smart sections: All, Pinned, Favorites, Folders.

### Finding
- SQLite FTS4 full-text index over titles and bodies, prefix matching, safe handling of search syntax.
- Search scoped to notes, archive or trash, with matching-text highlighting, snippets and recent searches.

### Interface
- Light, dark and system themes, five accent colours, adjustable text scale, reduce-motion switch.
- Grid, list and compact note layouts with sorting by edited, created, alphabetical or oldest.
- Edge-to-edge layout with matching system bars, bottom navigation, animated screens and staggered list reveals.
- Selection action bar takes over the bottom edge while notes are selected.

### Android integration
- Share text from any app into a new note (`ACTION_SEND`).
- Launcher shortcuts for new note and search.
- Note reminders via WorkManager notifications, re-armed at startup; asks for the Android 13+ notification permission the first time you set one.
- Auto Backup rules for the database and preferences.
- Adaptive launcher icon (existing).

## Architecture

```
data/       models, NotesDatabase (SQLite v2 + FTS), Preferences
markdown/   Markdown parser and Compose renderer (pure Kotlin parser)
ui/app/     screen definitions, AppState, root shell and navigation
ui/home/    home screen
ui/editor/  editor, formatting bar, tag/folder/reminder sheets
ui/library/ folders, tags, archive, trash, reminders screens
ui/search/  search screen
ui/settings/settings screen
ui/components/ shared design-system components
ui/theme/   colour tokens, typography, radii, motion
util/       date formatting and small text helpers
```

The database migrated from v1 automatically: existing notes keep their ids, text and pin state, and the search index is backfilled on first open.

## Build

Install JDK 17 or later and Android SDK Platform 35, then run:

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Set `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD` to sign a release build. For GitHub Actions, add repository secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`; pushing a `v*` tag builds and attaches the APK to a release.

## Known gaps

These are deliberately not implemented rather than faked:

- **Images, tables, attachments, drawing and audio recording.** The editor is Markdown-based; there is no media pipeline or drawing canvas yet.
- **PDF and HTML export.** Notes export as Markdown text through the share sheet (to Files, Drive, email, and so on).
- **Cloud sync and conflict handling.** The storage layer is local-only by design but isolated in `NotesDatabase`, so a sync layer can be added without touching the UI.
- **AI features.** No provider is wired up; adding one would mean a settings entry for a key plus a service layer.
- **Widgets, Quick Settings tile, biometric lock.** Not implemented.
- **Reminder reliability.** Reminders use WorkManager, which is not exact to the minute and may be delayed by Doze. There is no exact-alarm permission request. If notifications are denied, the reminder stays stored and is delivered once permission is granted.
- **Import.** Export exists; importing a Markdown or JSON file is not yet built.
