import { expect, test } from '@playwright/test';
import { Admin, adminAuth, join, newContext } from './helpers';

test.describe('languages', () => {
  let admin: Admin;

  test.beforeEach(async ({ request }) => {
    admin = new Admin(request);
    await admin.reset({}, ['Ann', 'Bob']);
  });

  test('a German browser gets German pages and errors', async ({ browser, request }, testInfo) => {
    await join(request, 'Bob');
    const page = await (await newContext(browser, testInfo, { locale: 'de-DE' })).newPage();
    await page.goto('/');
    await expect(page.getByRole('heading', { name: 'Wer bist du?' })).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'de');
    await expect(page.getByText('Vergeben', { exact: true })).toBeVisible();

    // An error from the server is German too.
    await page.getByLabel('Dein Name').fill('bob');
    await page.getByRole('button', { name: 'Mitmachen' }).click();
    await expect(page.getByText('„Bob“ ist schon vergeben.', { exact: false })).toBeVisible();

    await page.getByRole('button', { name: 'Ann' }).click();
    await page.getByRole('dialog').getByRole('button', { name: 'Ja, ich bin Ann' }).click();
    await expect(page.getByRole('heading', { name: 'Hallo, Ann' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Antworten speichern' })).toBeVisible();
    await page.screenshot({ path: testInfo.outputPath('de.png'), fullPage: true });

    // The switch changes the language and remembers it.
    await page.getByRole('button', { name: 'Show the page in English' }).click();
    await expect(page.getByRole('heading', { name: 'Hi, Ann' })).toBeVisible();
    await page.reload();
    await expect(page.getByRole('heading', { name: 'Hi, Ann' })).toBeVisible();
  });

  test('the admin and presenter pages are German', async ({ browser }, testInfo) => {
    const context = await newContext(browser, testInfo, { locale: 'de-DE', extraHTTPHeaders: adminAuth });
    const page = await context.newPage();
    await page.goto('/admin');
    await expect(page.getByRole('tab', { name: /Teilnehmende/ })).toBeVisible();
    await expect(page.getByText('Formular offen', { exact: true })).toBeVisible();
    await page.getByRole('tab', { name: 'Einstellungen' }).click();
    await expect(page.getByLabel('Maximale Gruppengröße')).toBeVisible();
    await page.screenshot({ path: testInfo.outputPath('admin-de.png'), fullPage: true });

    await page.goto('/present');
    await expect(page.getByRole('heading', { name: 'Scannen zum Mitmachen' })).toBeVisible();
  });
});
