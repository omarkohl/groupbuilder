import { readFileSync } from 'node:fs';
import { expect, test } from '@playwright/test';
import { Admin, adminPage, answer, join, newContext } from './helpers';

test.describe('admin', () => {
  let admin: Admin;

  test.beforeEach(async ({ request }) => {
    admin = new Admin(request);
    await admin.reset();
  });

  test('needs the password', async ({ request }) => {
    expect((await request.get('/admin')).status()).toBe(401);
    expect((await request.get('/api/admin/state')).status()).toBe(401);
  });

  test('makes a random join code that is easy to type', async ({ browser }, testInfo) => {
    const page = await adminPage(browser, testInfo);
    await page.goto('/admin');
    await page.getByRole('tab', { name: 'Settings' }).click();
    await page.getByRole('button', { name: 'Make a code' }).click();
    const code = await page.getByLabel('Join code (optional)').inputValue();
    expect(code).toMatch(/^[a-hjkmnp-z]{8}$/);
    await page.getByRole('button', { name: 'Make a code' }).click();
    await expect(page.getByLabel('Join code (optional)')).not.toHaveValue(code);

    await page.getByRole('button', { name: 'Save settings' }).click();
    await expect(page.getByText('Settings saved')).toBeVisible();
    expect((await admin.state()).joinCode).toHaveLength(8);
  });

  test('sets up an event, makes groups and publishes them', async ({ browser }, testInfo) => {
    const page = await adminPage(browser, testInfo);
    await page.goto('/admin');

    // Settings
    await page.getByRole('tab', { name: 'Settings' }).click();
    await page.getByLabel('Title').fill('Philosophy Night');
    await page.getByLabel('Topics').fill('Ethics\nLogic\n');
    await page.getByLabel('Maximum group size').fill('3');
    await page.getByRole('button', { name: 'Save settings' }).click();
    await expect(page.getByText('Settings saved')).toBeVisible();
    await expect(page.locator('#eventTitle')).toHaveText('Philosophy Night');

    // Names
    await page.getByRole('tab', { name: /Participants/ }).click();
    await page.getByRole('button', { name: 'Add names' }).click();
    await page.getByLabel('One name on each line').fill('Ann\nBob\nCid\nDan\nEve\nFay');
    await page.getByRole('dialog').getByRole('button', { name: 'Add' }).click();
    await expect(page.locator('#participants > li')).toHaveCount(6);
    await expect(page.locator('#statPeople')).toHaveText('6');

    // A participant answers; the admin page shows it without a reload.
    const participant = await (await newContext(browser, testInfo)).newPage();
    await participant.goto('/');
    await expect(participant.getByRole('heading', { name: 'Philosophy Night' })).toBeVisible();
    await participant.getByRole('button', { name: 'Ann' }).click();
    await participant.getByRole('button', { name: 'Yes, I am Ann' }).click();
    await participant.getByRole('button', { name: 'Avoid Bob' }).click();
    await participant.getByRole('button', { name: 'Ethics' }).click();
    await participant.getByRole('button', { name: 'Save answers' }).click();
    await expect(participant.getByText('All changes saved')).toBeVisible();

    const ann = page.locator('#participants > li[data-participant="Ann"]');
    await expect(ann.getByText('Answered')).toBeVisible({ timeout: 15_000 });
    await expect(ann).toContainText('Avoid: Bob');
    await expect(page.locator('#statAnswered')).toHaveText('1');

    // Close the form and make groups.
    await page.locator('label.switch strong', { hasText: 'Form open' }).click();
    await expect(page.getByText('The form is closed')).toBeVisible();
    await page.getByRole('tab', { name: /Groups/ }).click();
    await expect(page.getByText('5 people have not answered.', { exact: false })).toBeVisible();
    await page.getByRole('button', { name: 'Make groups' }).click();
    await expect(page.getByRole('heading', { name: 'Proposal for round 1' })).toBeVisible();
    await expect(page.locator('#proposal .group')).toHaveCount(2);
    await expect(page.locator('#proposal .group .pill.lang')).toHaveCount(2);
    const quality = page.getByLabel('Quality of the groups');
    await expect(quality).toContainText('“Avoid” wishes broken');
    await expect(quality).toContainText('Pairs met before');
    await page.getByRole('button', { name: 'Try again' }).click();
    await expect(page.getByRole('button', { name: 'Try again' })).toBeEnabled();
    await expect(page.locator('#proposal .group')).toHaveCount(2);
    await page.getByRole('button', { name: 'Accept round 1' }).click();
    await expect(page.getByRole('heading', { name: 'Round 1' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Make groups for round 2' })).toBeVisible();

    // Round 2, then remove it again.
    await page.getByRole('button', { name: 'Make groups' }).click();
    await page.getByRole('button', { name: 'Accept round 2' }).click();
    await expect(page.locator('#statRounds')).toHaveText('2');
    await page.getByRole('button', { name: 'Remove', exact: true }).click();
    await page.getByRole('dialog').getByRole('button', { name: 'Remove' }).click();
    await expect(page.locator('#statRounds')).toHaveText('1');

    // Publish
    await page.locator('label.switch strong', { hasText: 'Groups visible' }).click();
    await expect(page.getByText('Participants can see the groups')).toBeVisible();
    await expect(page.locator('#nextStep')).toContainText('participants can see their groups');

    await participant.reload();
    await expect(participant.getByText('Your group', { exact: true })).toBeVisible();
  });

  test('frees a name and can delete the answers', async ({ browser, request }, testInfo) => {
    const token = await join(request, 'Ann');
    await answer(request, token, { language: 'GERMAN' });
    const page = await adminPage(browser, testInfo);
    await page.goto('/admin');

    const row = page.locator('#participants > li[data-participant="Ann"]');
    await row.getByLabel('Actions for Ann').click();
    await row.getByRole('button', { name: 'Free name' }).click();
    await page.getByRole('dialog').getByLabel('Also delete the answers').check();
    await page.getByRole('dialog').getByRole('button', { name: 'Free name' }).click();
    await expect(page.getByText('The name is free')).toBeVisible();
    await expect(row.getByText('Name not picked')).toBeVisible();

    const ann = (await admin.state()).participants[0];
    expect(ann).toMatchObject({ token: null, submitted: false, language: 'BOTH' });
    expect((await request.get('/api/me', { headers: { 'X-Token': token } })).status()).toBe(401);
  });

  test('renames and deletes a participant', async ({ browser }, testInfo) => {
    await admin.reset({}, ['Ann', 'Bob']);
    const page = await adminPage(browser, testInfo);
    await page.goto('/admin');

    await page.getByLabel('Actions for Ann').click();
    await page.getByRole('button', { name: 'Rename' }).click();
    await page.getByRole('dialog').getByLabel('Name').fill('Anna');
    await page.getByRole('dialog').getByRole('button', { name: 'Rename' }).click();
    await expect(page.locator('#participants .name', { hasText: 'Anna' })).toBeVisible();

    await page.getByLabel('Actions for Bob').click();
    await page.getByRole('button', { name: 'Delete' }).click();
    await page.getByRole('dialog').getByRole('button', { name: 'Delete' }).click();
    await expect(page.locator('#participants > li')).toHaveCount(1);
  });

  test('search and filter the participants', async ({ browser, request }, testInfo) => {
    await admin.reset({}, ['Ann', 'Bob', 'Cid']);
    const token = await join(request, 'Bob');
    await answer(request, token, {});
    const page = await adminPage(browser, testInfo);
    await page.goto('/admin');

    await page.getByLabel('Search participants').fill('ci');
    await expect(page.locator('#participants > li')).toHaveCount(1);
    await page.getByLabel('Search participants').fill('');
    await page.getByLabel('Filter').selectOption('answered');
    await expect(page.locator('#participants > li')).toHaveText([/Bob/]);
  });

  test('resets everything', async ({ browser, request }, testInfo) => {
    await join(request, 'Ann');
    const page = await adminPage(browser, testInfo);
    await page.goto('/admin#settings');
    await page.getByRole('button', { name: 'Reset everything' }).click();
    await page.getByRole('dialog').getByRole('button', { name: 'Reset everything' }).click();
    await expect(page.getByText('Everything was reset')).toBeVisible();
    await expect(page.locator('#statPeople')).toHaveText('0');
    await expect(page.getByLabel('Title')).toHaveValue('Group Selection');
  });

  test('leaves out people who are not here and adds a late person', async ({ browser }, testInfo) => {
    await admin.reset({ maxGroupSize: 2 }, ['Ann', 'Bob', 'Cid', 'Dan', 'Eve']);
    await admin.settings({ maxGroupSize: 2, phase: 'CLOSED' });
    const page = await adminPage(browser, testInfo);
    await page.goto('/admin');

    await page.getByLabel('Dan is here').uncheck();
    await expect(page.getByText('Participants · 4 here')).toBeVisible();
    await page.locator('#filter').selectOption('absent');
    await expect(page.locator('#participants > li')).toHaveCount(1);
    await page.locator('#filter').selectOption('all');

    await page.getByRole('tab', { name: /Groups/ }).click();
    await expect(page.getByText('1 person is marked as not here and is left out.')).toBeVisible();
    await page.getByRole('button', { name: 'Make groups' }).click();
    await expect(page.locator('#proposal .members li')).toHaveCount(4);
    await expect(page.locator('#proposal')).not.toContainText('Dan');
    await page.getByRole('button', { name: 'Accept round 1' }).click();

    // Dan comes late.
    await page.getByRole('tab', { name: /Participants/ }).click();
    await page.getByLabel('Dan is here').check();
    await expect(page.locator('li[data-participant="Dan"]')).toContainText('Not in round 1');
    await page.getByLabel('Actions for Dan').click();
    await page.getByRole('button', { name: 'Add to round 1' }).click();
    await expect(page.getByText('Dan was added to round 1')).toBeVisible();
    await expect(page.locator('li[data-participant="Dan"]')).not.toContainText('Not in round 1');
    await page.getByRole('tab', { name: /Groups/ }).click();
    await expect(page.locator('[data-round="1"]')).toContainText('Dan');

    // Bulk actions
    await page.getByRole('tab', { name: /Participants/ }).click();
    await page.getByLabel('Who is here').click();
    await page.getByRole('button', { name: 'Mark people who have not answered as not here' }).click();
    await expect(page.getByText('Participants · 0 here')).toBeVisible();
    await page.getByLabel('Who is here').click();
    await page.getByRole('button', { name: 'Mark everyone as here' }).click();
    await expect(page.locator('#statPeopleLabel')).toHaveText('Participants');
  });

  test('downloads a backup, starts a new event and restores the backup', async ({ browser, request }, testInfo) => {
    const token = await join(request, 'Ann');
    await answer(request, token, { language: 'GERMAN' });
    const page = await adminPage(browser, testInfo);
    await page.goto('/admin#settings');

    const download = page.waitForEvent('download');
    await page.getByRole('link', { name: 'Download backup' }).click();
    const file = testInfo.outputPath('backup.json');
    await (await download).saveAs(file);

    await page.getByRole('button', { name: 'Start a new event' }).click();
    const dialog = page.getByRole('dialog');
    await dialog.getByLabel('Download a backup first').uncheck();
    await dialog.getByRole('button', { name: 'Start a new event' }).click();
    await expect(page.getByText('A new event has started')).toBeVisible();
    let state = await admin.state();
    expect(state.participants.map((p: { name: string }) => p.name)).toEqual(['Ann']);
    expect(state.participants[0].submitted).toBe(false);

    await page.locator('#restore').setInputFiles(file);
    await page.getByRole('dialog').getByRole('button', { name: 'Restore' }).click();
    await expect(page.getByText('Backup restored')).toBeVisible();
    state = await admin.state();
    expect(state.participants[0].language).toBe('GERMAN');
  });

  test('exports and prints the groups', async ({ browser, request }, testInfo) => {
    for (const name of ['Ann', 'Bob', 'Cid', 'Dan']) await join(request, name);
    await admin.settings({ maxGroupSize: 2, phase: 'CLOSED' });
    await admin.post('/api/admin/proposal');
    await admin.post('/api/admin/proposal/accept');
    const page = await adminPage(browser, testInfo);
    await page.goto('/admin#groups');

    const download = page.waitForEvent('download');
    await page.getByRole('link', { name: 'Download as CSV' }).click();
    const csv = testInfo.outputPath('groups.csv');
    await (await download).saveAs(csv);
    const text = readFileSync(csv, 'utf8');
    expect(text).toContain('Round,Group,Location,Topic,Language,Name');
    expect(text.trim().split('\n')).toHaveLength(5);

    await page.evaluate(() => {
      window.print = () => {};
    });
    await page.locator('[data-round="1"]').getByRole('button', { name: 'Print' }).click();
    await page.emulateMedia({ media: 'print' });
    await expect(page.locator('.topbar')).toBeHidden();
    await expect(page.getByRole('button', { name: 'Make groups' })).toBeHidden();
    await expect(page.locator('[data-round="1"] .group')).toHaveCount(2);
    await page.pdf?.({ path: testInfo.outputPath('print.pdf') }).catch(() => {});
  });
});
