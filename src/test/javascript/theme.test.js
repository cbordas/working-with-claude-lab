const fs = require('fs');
const path = require('path');
const { loadApp, APP_PATH, readIndexHtml, createFakeApi, requireApp } = require('./setup/loadApp');

const CSS_PATH = path.join(path.dirname(APP_PATH), 'style.css');

describe('theme toggle (TODO-231)', () => {
  test('AC-1: the header toggle switches between light and dark and names the theme you will get', async () => {
    const { document } = await loadApp({ prefersColorScheme: 'light' });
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

  test('AC-3: the choice is saved to localStorage and restored on load; bad values fall back to the system theme', async () => {
    let { document } = await loadApp({ prefersColorScheme: 'light' });
    document.getElementById('theme-toggle').click();
    expect(window.localStorage.getItem('ops-theme')).toBe('dark');

    ({ document } = await loadApp({ storedTheme: 'dark', prefersColorScheme: 'light' }));
    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
    expect(document.getElementById('theme-toggle').textContent).toMatch(/light/i);

    ({ document } = await loadApp({ storedTheme: 'purple', prefersColorScheme: 'light' }));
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
    delete window.matchMedia;
    expect(document.getElementById('theme-toggle')).toBeNull();

    const api = createFakeApi();
    const app = requireApp().initApp(document, api.fetchImpl);
    await app.ready;

    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
    expect(document.querySelector('#kpi-on-time .kpi-value').textContent).toBe('93.7%');
    expect(document.getElementById('status-line').textContent).toBe('');
  });
});

describe('AC-4: with nothing saved the theme follows the operating system, dark when it says nothing', () => {
  const theme = (document) => document.documentElement.getAttribute('data-theme');

  test('system in dark mode opens dark', async () => {
    const { document } = await loadApp({ prefersColorScheme: 'dark' });
    expect(theme(document)).toBe('dark');
    expect(document.getElementById('theme-toggle').textContent).toMatch(/light/i);
  });

  test('system in light mode opens light', async () => {
    const { document } = await loadApp({ prefersColorScheme: 'light' });
    expect(theme(document)).toBe('light');
    expect(document.getElementById('theme-toggle').textContent).toMatch(/dark/i);
  });

  test('no system preference, or no matchMedia at all, opens dark', async () => {
    let { document } = await loadApp({ prefersColorScheme: null });
    expect(theme(document)).toBe('dark');
    ({ document } = await loadApp({ prefersColorScheme: 'none' }));
    expect(theme(document)).toBe('dark');
  });

  test('a saved choice beats the system setting', async () => {
    let { document } = await loadApp({ storedTheme: 'light', prefersColorScheme: 'dark' });
    expect(theme(document)).toBe('light');
    ({ document } = await loadApp({ storedTheme: 'dark', prefersColorScheme: 'light' }));
    expect(theme(document)).toBe('dark');
  });

  test('an invalid saved value follows the system setting', async () => {
    const { document } = await loadApp({ storedTheme: 'purple', prefersColorScheme: 'dark' });
    expect(theme(document)).toBe('dark');
  });

  test('with nothing saved a live system change is followed; after a click it is ignored', async () => {
    const { document, system } = await loadApp({ prefersColorScheme: 'light' });
    expect(theme(document)).toBe('light');

    system.setScheme('dark');
    expect(theme(document)).toBe('dark');
    system.setScheme('light');
    expect(theme(document)).toBe('light');

    document.getElementById('theme-toggle').click();
    expect(theme(document)).toBe('dark');
    system.setScheme('light');
    expect(theme(document)).toBe('dark');
    expect(window.localStorage.getItem('ops-theme')).toBe('dark');
  });
});
