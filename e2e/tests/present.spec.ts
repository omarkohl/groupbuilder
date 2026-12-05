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
});
