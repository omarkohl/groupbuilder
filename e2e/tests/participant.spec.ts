import { expect, test } from '@playwright/test';
import { Admin, adminPage, answer, join, newContext, personRow } from './helpers';

test.describe('participant', () => {
  let admin: Admin;

  test.beforeEach(async ({ request }) => {
    admin = new Admin(request);
  });

  test('names are in alphabetical order, without case', async ({ page, browser, request }, testInfo) => {
    await admin.reset({}, ['bob', 'Cid', 'Ärne', 'Ann', 'dan']);
    const order = ['Ann', 'Ärne', 'bob', 'Cid', 'dan'];
    await page.goto('/');
    await expect(page.locator('.name-btn > span:not(.avatar)')).toHaveText(order);

    const token = await join(request, 'Eve');
    await page.goto(`/?token=${token}`);
    await expect(page.locator('#people li .who')).toHaveText(order);

    const adminView = await adminPage(browser, testInfo);
    await adminView.goto('/admin');
    await adminView.getByRole('tab', { name: /Participants/ }).click();
    await expect(adminView.locator('li[data-participant]').first()).toBeVisible();
    const adminOrder = await adminView
      .locator('li[data-participant]')
      .evaluateAll(rows => rows.map(r => r.getAttribute('data-participant')));
    expect(adminOrder).toEqual([...order, 'Eve']);
  });

  test('web addresses in the description are links', async ({ page }) => {
    await admin.reset({
      description:
        'Read https://example.org/book?id=1 first.\nMore: www.example.com/notes, (see https://en.wikipedia.org/wiki/Owl_(bird)).\n<b>not bold</b>',
    });
    await page.goto('/');
    const description = page.locator('#description');
    await expect(description.getByRole('link', { name: 'https://example.org/book?id=1', exact: true })).toHaveAttribute(
      'href',
      'https://example.org/book?id=1',
    );
    await expect(description.getByRole('link', { name: 'www.example.com/notes', exact: true })).toHaveAttribute(
      'href',
      'https://www.example.com/notes',
    );
    await expect(
      description.getByRole('link', { name: 'https://en.wikipedia.org/wiki/Owl_(bird)', exact: true }),
    ).toBeVisible();
    await expect(description.getByRole('link')).toHaveCount(3);
    await expect(description).toContainText('first.');
    // Text stays text.
    await expect(description).toContainText('<b>not bold</b>');
    await expect(description.locator('b')).toHaveCount(0);
  });

  test('picks a name from the list, then nobody else can pick it', async ({ page, browser }, testInfo) => {
    await admin.reset({}, ['Ann', 'Bob', 'Cid']);
    await page.goto('/');
    await expect(page.getByRole('heading', { name: 'Reading Club' })).toBeVisible();

    await page.getByRole('button', { name: 'Ann' }).click();
    await page.getByRole('button', { name: 'Yes, I am Ann' }).click();
    await expect(page.getByRole('heading', { name: 'Hi, Ann' })).toBeVisible();
    await expect(page.getByText('Answers not saved yet')).toBeVisible();

    const other = await (await newContext(browser, testInfo)).newPage();
    await other.goto('/');
    const taken = other.getByRole('button', { name: /Ann/ });
    await expect(taken).toBeDisabled();
    await expect(taken).toContainText('Taken');
    await expect(other.getByRole('button', { name: 'Bob' })).toBeEnabled();
  });

  test('cancelling the name dialog does not register', async ({ page }) => {
    await admin.reset({}, ['Ann']);
    await page.goto('/');
    await page.getByRole('button', { name: 'Ann' }).click();
    await page.getByRole('button', { name: 'Cancel' }).click();
    await expect(page.getByRole('heading', { name: 'Who are you?' })).toBeVisible();
    expect((await admin.state()).participants[0].token).toBeNull();
  });

  test('joins with a new name and saves answers', async ({ page }) => {
    await admin.reset({}, ['Bob', 'Cid', 'Dan']);
    await page.goto('/');
    await page.getByPlaceholder('Your name').fill('Zoe');
    await page.getByRole('button', { name: 'Join' }).click();
    await expect(page.getByRole('heading', { name: 'Hi, Zoe' })).toBeVisible();

    await page.getByRole('button', { name: 'Together with Bob' }).click();
    await page.getByRole('button', { name: 'Avoid Cid' }).click();
    await page.getByRole('button', { name: 'AI safety' }).click();
    await page.getByRole('button', { name: 'English', exact: true }).click();
    await expect(page.getByText('You have unsaved changes')).toBeVisible();
    await expect(page.locator('#counters')).toContainText('Together: 1');
    await expect(page.locator('#counters')).toContainText('Avoid: 1 / 3');

    await page.getByRole('button', { name: 'Save answers' }).click();
    await expect(page.getByText('Your answers are saved. Thank you!')).toBeVisible();
    await expect(page.getByText('All changes saved')).toBeVisible();

    await page.reload();
    await expect(page.getByRole('button', { name: 'Together with Bob' })).toHaveAttribute('aria-pressed', 'true');
    await expect(page.getByRole('button', { name: 'Avoid Cid' })).toHaveAttribute('aria-pressed', 'true');
    await expect(page.getByRole('button', { name: 'AI safety' })).toHaveAttribute('aria-pressed', 'true');
    await expect(page.getByRole('button', { name: 'English', exact: true })).toHaveAttribute('aria-pressed', 'true');

    const zoe = (await admin.state()).participants.find((p: { name: string }) => p.name === 'Zoe');
    expect(zoe).toMatchObject({ submitted: true, language: 'ENGLISH', topics: ['AI safety'] });
  });

  test('a name that is taken cannot be used to join', async ({ page, request }) => {
    await admin.reset();
    await join(request, 'Ann');
    await page.goto('/');
    await page.getByPlaceholder('Your name').fill('ann');
    await page.getByRole('button', { name: 'Join' }).click();
    await expect(page.getByText('“Ann” is already taken.', { exact: false })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Who are you?' })).toBeVisible();
  });

  test('limits Avoid and keeps Together and Avoid apart', async ({ page }) => {
    await admin.reset({ maxEnemies: 2 }, ['Ann', 'Bob', 'Cid', 'Dan']);
    await page.goto('/');
    await page.getByRole('button', { name: 'Ann' }).click();
    await page.getByRole('button', { name: 'Yes, I am Ann' }).click();

    await page.getByRole('button', { name: 'Avoid Bob' }).click();
    await page.getByRole('button', { name: 'Avoid Cid' }).click();
    await expect(page.getByRole('button', { name: 'Avoid Dan' })).toBeDisabled();
    await expect(personRow(page, 'Cid')).toHaveClass(/avoid/);

    await page.getByRole('button', { name: 'Together with Bob' }).click();
    await expect(page.getByRole('button', { name: 'Avoid Bob' })).toHaveAttribute('aria-pressed', 'false');
    await expect(personRow(page, 'Bob')).toHaveClass(/together/);
    await expect(page.getByRole('button', { name: 'Avoid Dan' })).toBeEnabled();
  });

  test('frees the own name and the answers are deleted', async ({ page }) => {
    await admin.reset({}, ['Ann', 'Bob']);
    await page.goto('/');
    await page.getByRole('button', { name: 'Ann' }).click();
    await page.getByRole('button', { name: 'Yes, I am Ann' }).click();
    await page.getByRole('button', { name: 'Together with Bob' }).click();
    await page.getByRole('button', { name: 'Save answers' }).click();
    await expect(page.getByText('All changes saved')).toBeVisible();

    await page.getByRole('button', { name: 'Not Ann? Free this name' }).click();
    await page.getByRole('dialog').getByRole('button', { name: 'Free name' }).click();
    await expect(page.getByText('The name is free again.')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Ann' })).toBeEnabled();

    const ann = (await admin.state()).participants.find((p: { name: string }) => p.name === 'Ann');
    expect(ann).toMatchObject({ token: null, submitted: false, friends: [] });
  });

  test('the personal link works on another device', async ({ page, request }) => {
    await admin.reset({}, ['Bob']);
    const token = await join(request, 'Ann');
    await page.goto(`/?token=${token}`);
    await expect(page.getByRole('heading', { name: 'Hi, Ann' })).toBeVisible();
    await expect(page).toHaveURL(/\/$/);
    await expect(page.locator('.linkbox code')).toContainText(token);
  });

  test('when the admin frees the name, the old link stops working', async ({ page, request }) => {
    await admin.reset();
    const token = await join(request, 'Ann');
    await page.goto(`/?token=${token}`);
    await expect(page.getByRole('heading', { name: 'Hi, Ann' })).toBeVisible();

    await admin.post(`/api/admin/participants/${await admin.idOf('Ann')}/release`);
    await page.reload();
    await expect(page.getByRole('heading', { name: 'Who are you?' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Ann' })).toBeEnabled();
  });

  test('a closed form is read only', async ({ page, request }) => {
    await admin.reset({}, ['Bob']);
    const token = await join(request, 'Ann');
    await admin.settings({ phase: 'CLOSED' });
    await page.goto(`/?token=${token}`);
    await expect(page.getByText('The form is closed', { exact: false }).first()).toBeVisible();
    await expect(page.getByRole('button', { name: 'Together with Bob' })).toBeDisabled();
    await expect(page.getByRole('button', { name: 'Save answers' })).toBeHidden();
    await expect(page.getByRole('button', { name: /Free this name/ })).toBeHidden();
  });

  test('a visitor sees that registration is closed', async ({ page }) => {
    await admin.reset({ phase: 'CLOSED' });
    await page.goto('/');
    await expect(page.getByRole('heading', { name: 'Registration is closed' })).toBeVisible();
  });

  test('sees the own group when the groups are published', async ({ page, request }) => {
    await admin.reset({ maxGroupSize: 3 });
    const token = await join(request, 'Ann');
    for (const name of ['Bob', 'Cid', 'Dan', 'Eve', 'Fay']) await join(request, name);
    await answer(request, token, { topics: ['AI safety'], language: 'GERMAN' });
    await admin.settings({ maxGroupSize: 3, phase: 'CLOSED' });
    await admin.post('/api/admin/proposal');
    await admin.post('/api/admin/proposal/accept');

    await page.goto(`/?token=${token}`);
    await expect(page.getByText('Your group', { exact: true })).toBeHidden();

    await admin.settings({
      maxGroupSize: 3,
      phase: 'CLOSED',
      resultsPublished: true,
      locations: ['Kitchen', 'Garden'],
    });
    await page.reload();
    await expect(page.getByText('Your group', { exact: true })).toBeVisible();
    await expect(page.locator('.mygroup .where')).toHaveText(/Go to (Kitchen|Garden)/);
    await expect(page.locator('.mygroup .members li')).toHaveCount(3);
    await expect(page.locator('.mygroup .members li.me')).toContainText('Ann (you)');
    await expect(page.locator('.mygroup .pill.lang')).toHaveText('German');
    await page.getByText('Show all 2 groups').click();
    await expect(page.locator('.group')).toHaveCount(2);
    await expect(page.locator('.group.mine')).toHaveCount(1);
    await expect(page.locator('.group.mine .pill.lang')).toHaveText('German');
    await expect(page.locator('.group:not(.mine) .pill.lang')).toHaveText('German or English');
    await expect(page.locator('.group .pill.loc')).toHaveText(['Kitchen', 'Garden']);
  });

  test('the page shows the groups without a reload', async ({ page, request }) => {
    await admin.reset({ maxGroupSize: 3, phase: 'CLOSED' });
    await admin.settings({ maxGroupSize: 3, phase: 'OPEN' });
    for (const name of ['Ann', 'Bob', 'Cid']) await join(request, name);
    await admin.settings({ maxGroupSize: 3, phase: 'CLOSED' });
    await page.goto('/');
    await expect(page.getByRole('heading', { name: 'Registration is closed' })).toBeVisible();

    await admin.post('/api/admin/proposal');
    await admin.post('/api/admin/proposal/accept');
    await admin.settings({ maxGroupSize: 3, phase: 'CLOSED', resultsPublished: true });
    await expect(page.getByText('Group A')).toBeVisible({ timeout: 20_000 });
  });
});
