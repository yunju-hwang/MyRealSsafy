# TRIPBIT OS — Design System Guide

TRIPBIT is presented as an independent **travel operating system**. Every feature is an
*application* that opens inside a program window on top of a sky-and-hills desktop.
Inspiration: early-2000s desktop OSes, reinterpreted with modern restraint —
white + pastel blue, straight structure, fine 1px borders, restrained shadows, highly legible type.

## Files
| File | Role |
|---|---|
| `os/tokens.css` | Design tokens (colours, type, spacing, radius, shadows). |
| `os/base.css` | Global reset + shared primitives (imported once in `main.js`). |
| `os/OsIcon.vue` | Retro icon set. App icons (32 grid, coloured) + glyphs (16 grid, `currentColor`). |
| `os/OsWindow.vue` | The program window frame (title bar, address bar, body, status bar). |
| `os/apps.js` | App registry (route ↔ title ↔ icon ↔ window size). |
| `os/windows.js` | Pinia window manager (open / minimised / maximised apps). |

## Window body contract
Each route view is rendered inside `<main class="os-window__body">`, which is a
**flex column with `overflow:auto` and `min-height:0`**.

* Simple/long content: just render it — the window body scrolls.
* App-style layouts (sidebar + panes, fixed toolbars): make the view root
  `class="os-app"` (`flex:1; min-height:0; display:flex; flex-direction:column`) and give
  inner panes their own `overflow:auto`. Never rely on page (document) scroll — the desktop never scrolls.
* Do not add an outer page title bar: the window title bar already names the app.
  Use an in-app toolbar (`.os-toolbar`) / sidebar (`.os-split` + `.os-sidebar`) / tabs (`.os-tabs`) instead.

## Rules
* White + pastel blue first. Accents (`--os-grass`, `--os-sun`, `--os-coral`, `--os-mint`, `--os-lilac`) only for status/meaning.
* Radius ≤ 6px (`--os-radius*`). No pill-shaped cards, no big rounded dashboard cards.
* Borders are 1px: `--os-line` (hairline), `--os-line-strong` (frames/controls).
* Shadows: `--os-shadow-sm` for controls, `--os-shadow`/`--os-shadow-pop` only for floating windows/menus.
* No decorative gradients (the only gradients are the desktop sky and the very subtle button face).
* Typography: `--os-font` (Pretendard) for UI, `--os-font-mono` for numbers/coordinates/dates/versions,
  `--os-font-pixel` (`.os-kicker`) for tiny retro labels only.
* Use `<style scoped>` for component styles; avoid `!important`.
* Reuse primitives: `.os-btn(.os-btn--primary|--ghost|--danger|--sm|--lg|--icon)`, `.os-input`, `.os-select`,
  `.os-textarea`, `.os-field`, `.os-check`, `.os-search`, `.os-well`, `.os-panel`, `.os-group` (fieldset+legend),
  `.os-toolbar`, `.os-split`, `.os-sidebar`, `.os-content`, `.os-statusbar`, `.os-nav/.os-nav__item`,
  `.os-tabs/.os-tab`, `.os-list/.os-row`, `.os-badge(--blue|--green|--sun|--coral)`, `.os-chip`,
  `.os-progress`, `.os-alert(--info|--ok)`, `.os-empty`, `.os-subwindow(__bar|__body)`, `.os-backdrop`, `.os-table`.
* Legacy semantic classes `.primary`, `.secondary`, `.error` are mapped to OS buttons/alerts for safety.
