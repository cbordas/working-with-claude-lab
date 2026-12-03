# TODO-234: No light flash on load when the dark theme is saved

**Type:** Bug
**Area:** Frontend
**Priority:** Low

## Story

As a member of the Marlowe & Finch operations team, when I have chosen the dark
theme and the wall screen reloads at night, I want the page to open dark straight
away, so that it does not briefly light up the room.

Found in the `/code-review` of TODO-231. Today `index.html` ships with
`data-theme="light"` and the saved theme is only applied when `app.js` runs at the
end of `<body>` (on `DOMContentLoaded`). Between the first paint and that moment the
page can show the light background, so a saved dark theme flashes light on every
load or refresh.

## Why it was not fixed in TODO-231

The proper fix needs a small inline script in `<head>` that reads
`localStorage['ops-theme']` and sets `data-theme` before the first paint. That is a
design decision (inline script in the page, duplicated read of the storage key,
possible Content-Security-Policy impact) that the approved plan for TODO-231 left out
on purpose, and it is not covered by any acceptance criterion there.

## Acceptance criteria

- **AC-1** With `localStorage['ops-theme'] = 'dark'`, the first painted frame of the
  page is already dark (no light background visible on load or refresh).
- **AC-2** With nothing stored, or an invalid value, the page still opens in the
  default theme, with no change from TODO-231.
- **AC-3** The storage key and the list of valid themes are defined once, not
  duplicated between the inline script and `app.js` (or the duplication is tested).

Fences:

- Both test suites stay green (`./mvnw test` and `npm test`).
- Frontend only: no Java changes.
- No new dependencies.

## Open questions

- Is an inline script in `<head>` acceptable, or should the page avoid inline scripts
  (for a future Content-Security-Policy)? If not, the alternative is a separate tiny
  `theme-init.js` loaded synchronously in `<head>`.

## Definition of done

- Run `./mvnw test` and `npm test` and report both counts.
- New element ids are registered in `src/test/javascript/setup/loadApp.js`.
- Restart the app so the reviewer can click it.
