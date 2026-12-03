# TODO-234: No wrong-theme flash on load

**Type:** Bug
**Area:** Frontend
**Priority:** Low

## Story

As a member of the Marlowe & Finch operations team, when the dashboard reloads I want
it to open in the right theme straight away, without briefly showing the other one.

Found in the `/code-review` of TODO-231. `index.html` ships with
`data-theme="dark"` (the fallback of AC-4) and the real theme (saved choice, else the
operating system setting) is only applied when `app.js` runs at the end of `<body>`
(on `DOMContentLoaded`). Between the first paint and that moment the page can show the
dark theme, so anyone whose saved choice or system setting is light sees a brief dark
flash on every load or refresh. (Dark-to-light is the less harmful direction for the
wall screen at night, which is why it is low priority.)

## Why it was not fixed in TODO-231

The proper fix needs a small inline script in `<head>` that reads
`localStorage['ops-theme']` and the system setting and sets `data-theme` before the
first paint. That is a
design decision (inline script in the page, duplicated read of the storage key,
possible Content-Security-Policy impact) that the approved plan for TODO-231 left out
on purpose, and it is not covered by any acceptance criterion there.

## Acceptance criteria

- **AC-1** With `localStorage['ops-theme'] = 'light'`, or nothing stored and the
  system in light mode, the first painted frame of the page is already light (no dark
  background visible on load or refresh).
- **AC-2** The rules of TODO-231 AC-4 (saved choice, then system, then dark) are
  unchanged.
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
