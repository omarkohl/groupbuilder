import { expect, test } from '@playwright/test';
import { Admin, adminPage, answer, expectNoHorizontalScroll, join } from './helpers';

// Long names and many people must not break the layout on small screens.
const names = ['Maximiliane Hohenzollern-Sigmaringen', 'Bob', 'Cid', 'Dan', 'Eve', 'Fay', 'Gus', 'Hal', 'Ivy', 'Jo'];

test('pages fit the screen', async ({ page, browser, request }, testInfo) => {
  const admin = new Admin(request);
  await admin.reset({ maxGroupSize: 4 }, names.slice(1));

  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Who are you?' })).toBeVisible();
  await expect(page.getByPlaceholder('Search your name')).toBeVisible();
  await expectNoHorizontalScroll(page);

  const token = await join(request, names[0]);
  await answer(request, token, { topics: ['AI safety'] });
  await page.goto(`/?token=${token}`);
  await expect(page.getByRole('heading', { name: /Hi, Maximiliane/ })).toBeVisible();
  await expectNoHorizontalScroll(page);
  await page.screenshot({ path: testInfo.outputPath('answers.png'), fullPage: true });

  await admin.settings({ maxGroupSize: 4, phase: 'CLOSED' });
  await admin.post('/api/admin/proposal');
  await admin.post('/api/admin/proposal/accept');
  await admin.settings({
    maxGroupSize: 4,
    phase: 'CLOSED',
    resultsPublished: true,
    locations: ['Table 1 by the big window', 'Kitchen'],
  });
  await page.reload();
  await expect(page.getByText('Your group', { exact: true })).toBeVisible();
  await expectNoHorizontalScroll(page);
  await page.screenshot({ path: testInfo.outputPath('results.png'), fullPage: true });

  await page.goto('/present');
  await expect(page.locator('.present-group')).toHaveCount(3);
  await expectNoHorizontalScroll(page);
  await page.screenshot({ path: testInfo.outputPath('present.png'), fullPage: true });

  const adminView = await adminPage(browser, testInfo);
  for (const tab of ['participants', 'groups', 'settings']) {
    await adminView.goto(`/admin#${tab}`);
    await expect(adminView.locator('#statPeople')).toHaveText(String(names.length));
    await expectNoHorizontalScroll(adminView);
    await adminView.screenshot({ path: testInfo.outputPath(`admin-${tab}.png`), fullPage: true });
  }
});
