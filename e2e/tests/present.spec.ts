import { expect, test } from '@playwright/test';
import { Admin, adminAuth, expectNoHorizontalScroll, join } from './helpers';

test.describe('presenter mode', () => {
  let admin: Admin;

  test.beforeEach(async ({ request }) => {
    admin = new Admin(request);
    await admin.reset({ maxGroupSize: 3 });
    for (const name of ['Ann', 'Bob', 'Cid', 'Dan', 'Eve', 'Fay']) await join(request, name);
    await admin.settings({ maxGroupSize: 3, phase: 'CLOSED' });
  });

  async function makeRound() {
    await admin.post('/api/admin/proposal');
    await admin.post('/api/admin/proposal/accept');
  }

  test('waits until the groups are published, then shows them without a reload', async ({ page }) => {
    await makeRound();
    await page.goto('/present');
    await expect(page.getByRole('heading', { name: 'The groups will appear here soon.' })).toBeVisible();
    await expect(page.locator('.present-group')).toHaveCount(0);

    await admin.settings({ maxGroupSize: 3, phase: 'CLOSED', resultsPublished: true });
    await expect(page.locator('.present-group')).toHaveCount(2, { timeout: 10_000 });
    await expect(page.locator('.present-group .members li')).toHaveCount(6);
    await expect(page.locator('.present-group .pill.lang')).toHaveCount(2);
    await expect(page.getByRole('button', { name: 'Previous round' })).toBeHidden();
    await expectNoHorizontalScroll(page);
  });

  test('switches between rounds and starts with the newest', async ({ page }, testInfo) => {
    await makeRound();
    await makeRound();
    await admin.settings({ maxGroupSize: 3, phase: 'CLOSED', resultsPublished: true });
    await page.goto('/present');
    await expect(page.getByText('Round 2 of 2')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Next round' })).toBeDisabled();
    await page.screenshot({ path: testInfo.outputPath('present.png'), fullPage: true });

    await page.getByRole('button', { name: 'Previous round' }).click();
    await expect(page.getByText('Round 1 of 2')).toBeVisible();
    await page.keyboard.press('ArrowRight');
    await expect(page.getByText('Round 2 of 2')).toBeVisible();
    await expectNoHorizontalScroll(page);
  });

  test('follows the round of the timer, but lets people look at other rounds', async ({ page, request }, testInfo) => {
    await makeRound();
    await makeRound();
    await admin.settings({ maxGroupSize: 3, phase: 'CLOSED', resultsPublished: true });
    const startTimer = (round: number) =>
      request.put('/api/admin/timer', { headers: adminAuth, data: { round, minutes: 10 } });
    expect((await startTimer(1)).ok()).toBeTruthy();

    await page.clock.install();
    await page.goto('/present');
    const label = page.locator('#roundLabel');
    const now = page.getByRole('button', { name: 'Back to now' });
    // The round of the timer, not the newest round.
    await expect(label).toHaveText('Round 1 of 2 Now');
    await expect(page.locator('#timerTime')).toBeVisible();
    await expect(now).toBeHidden();

    // Another round: no big timer, only a line about the round that runs now.
    await page.keyboard.press('ArrowRight');
    await expect(label).toHaveText('Round 2 of 2');
    await expect(page.locator('#timerTime')).toBeHidden();
    await expect(page.locator('#timerRound')).toHaveText(/^Now: round 1 · \d+:\d\d$/);
    await page.screenshot({ path: testInfo.outputPath('present-other-round.png') });
    // The page stays there when it updates.
    await page.clock.fastForward(10_000);
    await expect(label).toHaveText('Round 2 of 2');

    await now.click();
    await expect(label).toHaveText('Round 1 of 2 Now');
    await expect(now).toBeHidden();
    await expect(page.locator('#timerTime')).toBeVisible();

    // After 2 minutes without a key press, the page goes back by itself.
    await page.keyboard.press('ArrowRight');
    await expect(label).toHaveText('Round 2 of 2');
    await page.keyboard.press('ArrowLeft');
    await page.keyboard.press('ArrowRight');
    await page.clock.fastForward('01:50');
    await expect(label).toHaveText('Round 2 of 2');
    await page.clock.fastForward('00:15');
    await expect(label).toHaveText('Round 1 of 2 Now');

    // A timer for another round: the page goes there.
    await page.keyboard.press('ArrowLeft');
    await page.keyboard.press('Home');
    await expect(label).toHaveText('Round 1 of 2 Now');
    expect((await request.delete('/api/admin/timer', { headers: adminAuth })).ok()).toBeTruthy();
    expect((await startTimer(2)).ok()).toBeTruthy();
    await page.clock.fastForward(6_000);
    await expect(label).toHaveText('Round 2 of 2 Now');
  });

  test('shows a QR code to join while the form is open', async ({ page, request }, testInfo) => {
    await admin.settings({ maxGroupSize: 3, phase: 'OPEN', baseUrl: 'https://laptop.tail1234.ts.net/' });
    await page.goto('/present');
    await expect(page.getByRole('heading', { name: 'Scan to join' })).toBeVisible();
    await expect(page.getByText('laptop.tail1234.ts.net', { exact: true })).toBeVisible();
    await expect(page.getByText('6 people have joined')).toBeVisible();
    const qr = page.getByAltText('QR code for https://laptop.tail1234.ts.net/');
    await expect(qr).toBeVisible();
    expect(await qr.evaluate((img: HTMLImageElement) => img.naturalWidth)).toBeGreaterThan(0);
    await expectNoHorizontalScroll(page);
    await page.screenshot({ path: testInfo.outputPath('join.png') });

    // The personal link of a participant uses the public address too.
    const token = await join(request, 'Gus');
    await page.goto(`/?token=${token}`);
    await expect(page.locator('.linkbox')).toContainText('https://laptop.tail1234.ts.net/?token=');
  });

  test('with a join code, the QR code and the admin link contain it', async ({ browser, page }, testInfo) => {
    await admin.settings({ maxGroupSize: 3, phase: 'OPEN', joinCode: 'OWL7' });

    // Without the code, a visitor sees no names.
    await page.goto('/');
    await expect(page.getByRole('heading', { name: 'Enter the join code' })).toBeVisible();
    await page.getByLabel('Join code').fill('nope');
    await page.getByRole('button', { name: 'Continue' }).click();
    await expect(page.getByText('This code is wrong.')).toBeVisible();
    await page.getByLabel('Join code').fill('owl7');
    await page.getByRole('button', { name: 'Continue' }).click();
    await expect(page.getByRole('heading', { name: 'Who are you?' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Ann' })).toBeVisible();

    // The projector page opened from the admin page shows the code and puts it in the QR code.
    const projector = await (await browser.newContext({ baseURL: testInfo.project.use.baseURL })).newPage();
    await projector.goto('/present');
    await expect(projector.getByRole('heading', { name: 'This page needs the join code.' })).toBeVisible();
    await projector.goto('/present?code=OWL7');
    await expect(projector.getByText('Join code: OWL7')).toBeVisible();
    await expect(projector.locator('img.qr')).toHaveAttribute('alt', /\?code=OWL7$/);

    // A QR code link opens the event directly.
    const phone = await (await browser.newContext({ baseURL: testInfo.project.use.baseURL })).newPage();
    await phone.goto('/?code=OWL7');
    await expect(phone.getByRole('heading', { name: 'Who are you?' })).toBeVisible();
    await expect(phone).toHaveURL(/\/$/);
  });
});
