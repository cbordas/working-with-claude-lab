const fs = require('fs');
const path = require('path');
const { loadApp, APP_PATH, readIndexHtml, createFakeApi, requireApp } = require('./setup/loadApp');

const CSS_PATH = path.join(path.dirname(APP_PATH), 'style.css');

describe('theme toggle (TODO-231)', () => {
  test('AC-1: the header toggle switches between light and dark and names the theme you will get', async () => {
    const { document } = await loadApp();
    const html = document.documentElement;
    const toggle = document.getElementById('theme-toggle');

    expect(document.getElementById('app-header').contains(toggle)).toBe(true);
    expect(html.getAttribute('data-theme')).toBe('light');
    expect(toggle.textContent).toMatch(/dark/i);

    toggle.click();
    expect(html.getAttribute('data-theme')).toBe('dark');
    expect(toggle.textContent).toMatch(/light/i);

    toggle.click();
    expect(html.getAttribute('data-theme')).toBe('light');
    expect(toggle.textContent).toMatch(/dark/i);
  });

  test('AC-2: colours live in CSS variables per theme, the charts use them and app.js has none', () => {
    const css = fs.readFileSync(CSS_PATH, 'utf8');
    const js = fs.readFileSync(APP_PATH, 'utf8');

    expect(css).toMatch(/\[data-theme="light"\]/);
    expect(css).toMatch(/\[data-theme="dark"\]/);

    const darkBlock = css.match(/\[data-theme="dark"\]\s*\{([^}]*)\}/)[1];
    ['--chart-bar', '--chart-bar-warn', '--chart-label', '--chart-value'].forEach((name) => {
      expect(darkBlock).toContain(name + ':');
    });

    // Every .bar* rule in the charts fills from a variable.
    const barRules = css.match(/\.chart-svg \.bar[^{]*\{[^}]*\}/g);
    expect(barRules.length).toBeGreaterThanOrEqual(4);
    barRules.forEach((rule) => expect(rule).toMatch(/fill:\s*var\(--/));

    // No colour literal is duplicated in JavaScript.
    expect(js).not.toMatch(/#[0-9a-fA-F]{3,6}\b|rgba?\(|hsla?\(/);
  });

  test('AC-3: the choice is saved to localStorage and restored on load; bad values fall back to light', async () => {
    let { document } = await loadApp();
    document.getElementById('theme-toggle').click();
    expect(window.localStorage.getItem('ops-theme')).toBe('dark');

    ({ document } = await loadApp({ storedTheme: 'dark' }));
    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
    expect(document.getElementById('theme-toggle').textContent).toMatch(/light/i);

    ({ document } = await loadApp({ storedTheme: 'purple' }));
    expect(document.documentElement.getAttribute('data-theme')).toBe('light');
  });

  test('a page without the toggle (stale cached index.html) still loads the dashboard', async () => {
    const body = readIndexHtml().match(/<body>([\s\S]*)<\/body>/)[1]
      .replace(/<script[^>]*><\/script>/g, '')
      .replace(/<button id="theme-toggle"[^>]*>[^<]*<\/button>/, '');
    document.body.innerHTML = body;
    document.documentElement.removeAttribute('data-theme');
    window.localStorage.clear();
    window.localStorage.setItem('ops-theme', 'dark');
    expect(document.getElementById('theme-toggle')).toBeNull();

    const api = createFakeApi();
    const app = requireApp().initApp(document, api.fetchImpl);
    await app.ready;

    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
    expect(document.querySelector('#kpi-on-time .kpi-value').textContent).toBe('93.7%');
    expect(document.getElementById('status-line').textContent).toBe('');
  });
});
