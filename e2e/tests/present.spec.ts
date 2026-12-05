import { expect, test } from '@playwright/test';
import { Admin, expectNoHorizontalScroll, join } from './helpers';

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
});
