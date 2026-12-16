import { Browser, Locator, Page, devices, expect, test } from '@playwright/test';
import { execFileSync } from 'node:child_process';
import path from 'node:path';
import { ADMIN_PASSWORD } from '../playwright.config';
import { Admin, adminAuth, answer, join } from '../tests/helpers';

// Makes the screenshots in docs/images ("make screenshots"). Needs cwebp (Ubuntu: apt install webp).

const settings = {
  title: 'Reading Club',
  description: 'Choose the texts you read and the people you want to talk with. See https://example.org/texts',
  topics: ['Climate change', 'AI safety', 'Housing', 'Fertility'],
  locations: ['Kitchen', 'Garden', 'Library'],
  maxGroupSize: 4,
  // Without it, the admin page shows a warning about localhost.
  baseUrl: 'https://groups.example.org',
};

const people = ['Ann', 'Bob', 'Cid', 'Dana', 'Eli', 'Fay', 'Gus', 'Hana', 'Ivo', 'Jun', 'Kim', 'Lea'];

// The sticky admin header would cover the cut-out parts.
const noSticky = '.topbar { position: static !important; }';

/** Saves the screenshot as docs/images/<name>.webp. */
async function save(page: Page, name: string, options: Parameters<Page['screenshot']>[0] = {}) {
  const png = test.info().outputPath(`${name}.png`);
  await page.screenshot({ ...options, path: png, style: noSticky, animations: 'disabled' });
  const webp = path.join(__dirname, '..', '..', 'docs', 'images', `${name}.webp`);
  execFileSync('cwebp', ['-quiet', '-q', '85', png, '-o', webp]);
}

/** A screenshot of the element, cut at maxHeight CSS pixels. */
async function saveElement(element: Locator, name: string, maxHeight = 10_000) {
  const page = element.page();
  await page.evaluate(() => window.scrollTo(0, 0));
  const box = await element.boundingBox();
  if (!box) throw new Error(`${name}: element not visible`);
  const pad = 12;
  await save(page, name, {
    fullPage: true,
    clip: {
      x: box.x - pad,
      y: box.y - pad,
      width: box.width + 2 * pad,
      height: Math.min(box.height, maxHeight) + 2 * pad,
    },
  });
}

async function newPage(browser: Browser, options: object): Promise<Page> {
  const context = await browser.newContext({ baseURL: test.info().project.use.baseURL, ...options });
  return context.newPage();
}

// Small viewports with 2x pixels: the text stays large and sharp when GitHub makes the image smaller.
const desktop = { ...devices['Desktop Chrome'], viewport: { width: 1000, height: 700 }, deviceScaleFactor: 2 };
const phone = devices['Pixel 7'];

test('screenshots for the docs', async ({ browser, request }) => {
  const admin = new Admin(request);
  await admin.reset(settings, [...people, 'Mo', 'Noor']);

  // Most people answered. Mo and Noor did not.
  const tokens: Record<string, string> = {};
  for (const name of people) tokens[name] = await join(request, name);
  const id = (name: string) => admin.idOf(name);
  const wishes: Record<string, { friends?: string[]; enemies?: string[]; topics: string[] }> = {
    Ann: { friends: ['Bob'], topics: ['Climate change', 'AI safety'] },
    Bob: { friends: ['Ann'], topics: ['Climate change'] },
    Cid: { enemies: ['Dana'], topics: ['AI safety', 'Housing'] },
    Dana: { topics: ['Housing'] },
    Eli: { friends: ['Fay', 'Gus'], topics: ['Fertility'] },
    Fay: { topics: ['Fertility', 'Housing'] },
    Gus: { topics: ['AI safety'] },
    Hana: { friends: ['Ivo'], topics: ['Climate change', 'Fertility'] },
    Ivo: { topics: ['Housing'] },
    Jun: { topics: ['AI safety', 'Climate change'] },
    Kim: { topics: [] },
  };
  for (const [name, w] of Object.entries(wishes)) {
    await answer(request, tokens[name], {
      friends: await Promise.all((w.friends ?? []).map(id)),
      enemies: await Promise.all((w.enemies ?? []).map(id)),
      topics: w.topics,
      language: name === 'Dana' ? 'GERMAN' : 'BOTH',
    });
  }

  // Participant: pick a name.
  const newcomer = await newPage(browser, phone);
  await newcomer.goto('/');
  await expect(newcomer.getByRole('button', { name: 'Mo' })).toBeVisible();
  await save(newcomer, 'participant-names');

  // Participant: the form, as Lea sees it on a phone.
  const lea = await newPage(browser, phone);
  await lea.goto(`/?token=${tokens.Lea}`);
  await lea.getByRole('button', { name: 'Together with Ann' }).click();
  await lea.getByRole('button', { name: 'Climate change' }).click();
  await lea.evaluate(() => window.scrollTo(0, 0));
  await save(lea, 'participant-form');
  await lea.getByRole('button', { name: 'Save answers' }).click();

  // Mo and Noor do not come.
  expect((await request.put('/api/admin/presence/unanswered', { headers: adminAuth })).ok()).toBeTruthy();

  // Admin: the top of the page, and the answers.
  const page = await newPage(browser, { ...desktop, httpCredentials: { username: 'admin', password: ADMIN_PASSWORD } });
  await page.goto('/admin');
  await page.getByRole('tab', { name: /Participants/ }).click();
  await expect(page.locator('li[data-participant]').first()).toBeVisible();
  await save(page, 'admin-overview');
  await saveElement(page.locator('[data-panel="participants"]'), 'admin-participants', 480);

  // Admin: settings.
  await page.getByRole('tab', { name: 'Settings' }).click();
  await saveElement(page.locator('#settings'), 'admin-settings', 640);

  // Admin: a proposal for round 1.
  await admin.settings({ ...settings, phase: 'CLOSED' });
  await page.reload();
  await page.getByRole('tab', { name: /Groups/ }).click();
  await page.getByRole('button', { name: 'Make groups' }).click();
  await expect(page.getByRole('heading', { name: 'Proposal for round 1' })).toBeVisible();
  await saveElement(page.locator('#proposal'), 'admin-proposal');
  await page.getByRole('button', { name: 'Accept round 1' }).click();
  await expect(page.getByRole('heading', { name: 'Round 1' })).toBeVisible();

  // Publish and start the timer.
  await admin.settings({ ...settings, phase: 'CLOSED', resultsPublished: true });
  const timer = await request.put('/api/admin/timer', { headers: adminAuth, data: { round: 1, minutes: 20 } });
  expect(timer.ok()).toBeTruthy();
  await page.reload();
  await expect(page.locator('[data-round="1"] [data-countdown]')).toBeVisible();
  await saveElement(page.locator('[data-round="1"]'), 'admin-groups');

  // Participant: the own group and the timer.
  await lea.reload();
  await expect(lea.locator('#timerCard')).toContainText('Round 1');
  await lea.evaluate(() => window.scrollTo(0, 0));
  await save(lea, 'participant-group');

  // Projector.
  const projector = await newPage(browser, { viewport: { width: 1280, height: 600 }, deviceScaleFactor: 2 });
  await projector.goto('/present');
  await expect(projector.locator('.present-group').first()).toBeVisible();
  await expect(projector.locator('#timer')).toBeVisible();
  await save(projector, 'present');
});
