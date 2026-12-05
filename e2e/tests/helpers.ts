import { APIRequestContext, Browser, BrowserContext, Page, TestInfo, expect } from '@playwright/test';
import { ADMIN_PASSWORD } from '../playwright.config';

export const adminAuth = { Authorization: 'Basic ' + Buffer.from(`admin:${ADMIN_PASSWORD}`).toString('base64') };

export type Settings = {
  title?: string;
  description?: string;
  topics?: string[];
  locations?: string[];
  maxGroupSize?: number;
  maxEnemies?: number;
  selfRegistration?: boolean;
  phase?: 'OPEN' | 'CLOSED';
  resultsPublished?: boolean;
  baseUrl?: string;
  joinCode?: string;
};

const defaults: Required<Settings> = {
  title: 'Reading Club',
  description: 'Tell us your wishes.',
  topics: ['Climate change', 'AI safety', 'Fertility'],
  locations: [],
  maxGroupSize: 3,
  maxEnemies: 3,
  selfRegistration: true,
  phase: 'OPEN',
  resultsPublished: false,
  baseUrl: '',
  joinCode: '',
};

async function ok(response: Promise<import('@playwright/test').APIResponse>) {
  const r = await response;
  expect(r.ok(), `${r.url()} -> ${r.status()} ${await r.text()}`).toBeTruthy();
  return r.json();
}

/** Admin API calls, used to prepare and check data quickly. */
export class Admin {
  constructor(private readonly request: APIRequestContext) {}

  state() {
    return ok(this.request.get('/api/admin/state', { headers: adminAuth }));
  }

  /** Deletes all data, then applies the settings and adds the names. */
  async reset(settings: Settings = {}, names: string[] = []) {
    await ok(this.request.post('/api/admin/reset', { headers: adminAuth }));
    await this.settings(settings);
    if (names.length) await ok(this.request.post('/api/admin/participants', { headers: adminAuth, data: { names } }));
  }

  settings(settings: Settings) {
    return ok(this.request.put('/api/admin/settings', { headers: adminAuth, data: { ...defaults, ...settings } }));
  }

  post(path: string) {
    return ok(this.request.post(path, { headers: adminAuth }));
  }

  async idOf(name: string): Promise<string> {
    const state = await this.state();
    return state.participants.find((p: { name: string }) => p.name === name).id;
  }
}

/** Registers a participant through the API and returns the personal token. */
export async function join(request: APIRequestContext, name: string): Promise<string> {
  return (await ok(request.post('/api/register', { data: { name } }))).token;
}

export function answer(request: APIRequestContext, token: string, answers: object) {
  return ok(request.put('/api/me', { headers: { 'X-Token': token }, data: answers }));
}

/** A new browser context with the same device as the test project (desktop or mobile). */
export function newContext(browser: Browser, testInfo: TestInfo, extra: object = {}): Promise<BrowserContext> {
  const { viewport, userAgent, deviceScaleFactor, isMobile, hasTouch, baseURL } = testInfo.project.use;
  return browser.newContext({ viewport, userAgent, deviceScaleFactor, isMobile, hasTouch, baseURL, ...extra });
}

export async function adminPage(browser: Browser, testInfo: TestInfo): Promise<Page> {
  const context = await newContext(browser, testInfo, {
    httpCredentials: { username: 'admin', password: ADMIN_PASSWORD },
  });
  return context.newPage();
}

/** The row of a person in the "Who should be in your group?" list. */
export function personRow(page: Page, name: string) {
  return page.locator('#people li', { hasText: name });
}

export async function expectNoHorizontalScroll(page: Page) {
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
  expect(overflow, 'page is wider than the screen').toBeLessThanOrEqual(0);
}
