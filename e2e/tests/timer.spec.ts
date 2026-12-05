import { expect, test } from '@playwright/test';
import { Admin, adminAuth, adminPage, join } from './helpers';

test('the admin runs a round timer that participants and the projector show', async ({
  browser,
  page,
  request,
}, testInfo) => {
  const admin = new Admin(request);
  await admin.reset({ maxGroupSize: 2 });
  const token = await join(request, 'Ann');
  for (const name of ['Bob', 'Cid', 'Dan']) await join(request, name);
  await admin.settings({ maxGroupSize: 2, phase: 'CLOSED', resultsPublished: true, locations: ['Kitchen', 'Garden'] });
  await admin.post('/api/admin/proposal');
  await admin.post('/api/admin/proposal/accept');

  const adminView = await adminPage(browser, testInfo);
  await adminView.goto('/admin#groups');
  await adminView.getByLabel('Minutes for round 1').fill('3');
  await adminView.getByRole('button', { name: 'Start timer' }).click();
  await expect(adminView.getByText('Timer started')).toBeVisible();
  await expect(adminView.locator('[data-round="1"] [data-countdown]')).toHaveText(/^(3:00|2:5\d)$/);
  await expect(adminView.locator('#timerNotice')).toContainText('Round 1:');

  // The participant sees the countdown, the group and the place.
  await page.goto(`/?token=${token}`);
  const card = page.locator('#timerCard');
  await expect(card).toContainText('Round 1');
  await expect(card).toContainText(/Group [AB] · (Kitchen|Garden)/);
  await expect(page.locator('#timerTime')).toHaveText(/^(3:00|2:5\d)$/);
  await expect(page.locator('#timerNote')).toContainText('Ends at');
  await page.screenshot({ path: testInfo.outputPath('participant-timer.png'), fullPage: true });

  const projector = await (await browser.newContext({ baseURL: testInfo.project.use.baseURL })).newPage();
  await projector.goto('/present');
  await expect(projector.locator('#timer')).toBeVisible();
  await expect(projector.locator('#timerRound')).toHaveText('Round 1');

  // Pause: the other pages follow within a few seconds.
  await adminView.getByRole('button', { name: 'Pause' }).click();
  await expect(adminView.getByRole('button', { name: 'Resume' })).toBeVisible();
  await expect(page.locator('#timerNote')).toHaveText('Paused', { timeout: 10_000 });
  await expect(projector.locator('#timerNote')).toHaveText('Paused', { timeout: 10_000 });
  await projector.screenshot({ path: testInfo.outputPath('projector-timer.png') });
  await adminView.getByRole('button', { name: 'Resume' }).click();
  await expect(adminView.getByRole('button', { name: 'Pause' })).toBeVisible();

  // Shorten the round to the end.
  for (let i = 0; i < 3; i++) {
    await adminView.getByRole('button', { name: '1 minute less' }).click();
  }
  await expect(adminView.locator('[data-round="1"] [data-countdown]')).toHaveText('0:00');
  await expect(page.locator('#timerNote')).toHaveText('Time is up. Please come back.', { timeout: 10_000 });
  await expect(card).toHaveClass(/over/);

  await adminView.getByRole('button', { name: 'Stop timer' }).click();
  await expect(adminView.getByRole('button', { name: 'Start timer' })).toBeVisible();
  await expect(card).toBeHidden({ timeout: 10_000 });
  await expect(projector.locator('#timer')).toBeHidden({ timeout: 10_000 });
});

test('with a timer, only its round is open; the newest round comes first', async ({
  browser,
  page,
  request,
}, testInfo) => {
  const admin = new Admin(request);
  await admin.reset({ maxGroupSize: 2 });
  const token = await join(request, 'Ann');
  for (const name of ['Bob', 'Cid', 'Dan']) await join(request, name);
  await admin.settings({ maxGroupSize: 2, phase: 'CLOSED', resultsPublished: true });
  for (let i = 0; i < 2; i++) {
    await admin.post('/api/admin/proposal');
    await admin.post('/api/admin/proposal/accept');
  }
  const startTimer = (round: number) =>
    request.put('/api/admin/timer', { headers: adminAuth, data: { round, minutes: 10 } });

  await page.goto(`/?token=${token}`);
  const rounds = page.locator('details.round');
  await expect(rounds).toHaveCount(2);
  await expect(rounds.nth(0)).toHaveAttribute('data-round', '2');
  // Without a timer, all rounds are open.
  await expect(rounds.nth(0)).toHaveAttribute('open', '');
  await expect(rounds.nth(1)).toHaveAttribute('open', '');

  expect((await startTimer(1)).ok()).toBeTruthy();
  const round1 = page.locator('details.round[data-round="1"]');
  const round2 = page.locator('details.round[data-round="2"]');
  await expect(round2).not.toHaveAttribute('open', '', { timeout: 10_000 });
  await expect(round1).toHaveAttribute('open', '');
  await expect(round1.locator('> summary')).toContainText('Now');

  // The user can open a round. It stays open when the page updates.
  await round2.locator('> summary').click();
  await expect(round2).toHaveAttribute('open', '');
  await page.waitForTimeout(6000);
  await expect(round2).toHaveAttribute('open', '');

  // A timer for another round closes the other rounds again.
  const adminView = await adminPage(browser, testInfo);
  await adminView.goto('/admin#groups');
  // Only one timer at a time: the start button of the other round is disabled.
  await expect(adminView.locator('[data-act="timerStart"][data-timer-round="2"]')).toBeDisabled();
  await adminView.getByRole('button', { name: 'Stop timer' }).click();
  await expect(adminView.locator('[data-act="timerStart"][data-timer-round="2"]')).toBeEnabled();

  expect((await startTimer(2)).ok()).toBeTruthy();
  await expect(round1).not.toHaveAttribute('open', '', { timeout: 10_000 });
  await expect(round2).toHaveAttribute('open', '');
  await page.screenshot({ path: testInfo.outputPath('participant-rounds.png'), fullPage: true });
});
