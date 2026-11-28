# Design system — LIBRARIUM

Version: 1.0  
Visual direction: warm, light, quiet, editorial, bookish

## 1. Design intent

LIBRARIUM should feel like a beautifully typeset private book catalogue. The covers provide most of the color; the interface itself stays warm, restrained, and readable.

Avoid:
- A generic admin dashboard look.
- Excessive cards nested inside cards.
- Bright neon colors and heavy gradients.
- Tiny metadata text.
- Excessive outlines, pills, badges, and decorative icons.
- Dense charts on the Home screen.

## 2. Color tokens

Use semantic Compose color tokens rather than raw hex values throughout feature UI.

| Token | Hex | Use |
|---|---|---|
| `canvas` | `#F7F3EC` | Main screen background |
| `surface` | `#FFFCF7` | Elevated/light surfaces |
| `surfaceVariant` | `#F0E9DF` | Subtle grouped areas |
| `ink` | `#332D27` | Primary text |
| `inkSecondary` | `#81766A` | Secondary labels |
| `accent` | `#80664B` | Primary action, selected state |
| `accentSoft` | `#E9DDCC` | Soft accent surface |
| `success` | `#71836A` | Completed state |
| `warning` | `#B1844F` | Paused/attention state |
| `danger` | `#A65D50` | Destructive/abandoned state |
| `divider` | `#E9E1D6` | Separators |

Text and controls must meet practical contrast requirements. If a token fails contrast on its actual background, adjust the foreground—not merely the background.

## 3. Typography

- Use a readable sans-serif for navigation, controls, body text, metadata, and numeric statistics.
- Use a restrained serif family for editorial book titles, screen headings, and selected prominent labels.
- Prefer platform serif/sans families in v1 to avoid bundling font files and licensing/asset overhead. The typography layer should make changing fonts later straightforward.
- Use tabular numerals for durations, counts, and statistics.
- Preserve user font scaling; do not hard-code tiny text.

## 4. Shape and spacing

Suggested spacing scale in dp: 4, 8, 12, 16, 20, 24, 32.

- Screen horizontal inset: 20 dp on typical phones; adapt on wider screens.
- Standard section gap: 24 dp.
- Dense list row vertical padding: at least 12 dp.
- Cover corners: 6–10 dp; avoid excessive pill-shaped cover masks.
- Controls can use moderate rounding; large surfaces should not look bubbly.
- Minimum interactive target: 48 dp.

## 5. Book covers

- Typical cover ratio: 2:3.
- Grid cards show cover first; title and author remain readable below/alongside depending on layout.
- Use local thumbnails in Lazy grids; do not decode original source files for every cell.
- Preserve aspect ratio; do not stretch.
- Missing covers use a designed neutral placeholder with a subtle book glyph and title/author when space allows.
- Never show a broken remote-image icon.

## 6. Navigation and screens

Bottom navigation:
- Главная
- Библиотека
- Статистика
- Настройки

A prominent add action is reachable from Home and Library. Add flows should use a focused dialog/sheet/screen—not a giant multi-field form on first tap.

### Home

Priority order:
1. Greeting/date (subtle).
2. Currently reading card(s).
3. Currently listening card(s).
4. Small month summary.
5. Recently completed.

Avoid dense charting or excessive sections. If there are no active records, show a helpful empty state and one clear Add/Choose book action.

### Library

- Default grid view.
- Toggle to compact list.
- Search field and clearly accessible filters/sort.
- Keep current filters visible and easy to clear.
- Use stable lazy-list keys.

### Work detail

- Strong cover/title/author hierarchy.
- Show series and collection membership as secondary navigation.
- Reading status and primary action near the top.
- Reading history and sessions below.
- Separate active time and calendar elapsed time visually and textually.

### Collection detail

- Collection cover/title and progress.
- Ordered member works.
- One-tap completion state per member.
- Aggregate statistics clearly labelled as collection totals.

### Statistics

- Use readable summary numbers first, then a small number of useful charts.
- Distinguish unique works from completed reading records.
- Label units explicitly (hours/minutes, books, days).
- Avoid chart decoration and 3D effects.

## 7. Interaction and motion

- Motion is short and purposeful: subtle screen transitions, progress changes, cover/list state transitions.
- Avoid celebratory animations or gamification.
- Use haptics only for meaningful actions if available and subtle.
- Destructive operations require confirmation and plain-language consequences.
- A timer button must immediately reflect its state and survive navigation away from the screen.

## 8. Accessibility and localization

- Provide TalkBack labels for cover artwork when the title is not otherwise announced.
- Decorative images should not create redundant announcements.
- Use minimum 48 dp interactive targets.
- Support Android system font scaling and display-size changes.
- Do not encode state using color alone; include text/icon semantics.
- Store all user-facing strings in resources; Russian is the first locale.
- Use locale-aware sorting for Cyrillic and Latin names.

## 9. Launcher identity

- App name: LIBRARIUM.
- Visual mark: open book with a bookmark, dark walnut ink on warm cream.
- No text inside launcher icon.
- Provided adaptive icon resources should be used as the initial launcher artwork.
- Keep icon artwork within Android adaptive-icon safe zone so circle/squircle masks do not cut important parts.
