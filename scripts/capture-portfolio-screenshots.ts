/**
 * Recapture the ProductPilot portfolio screenshots from a running demo.
 *
 * Requires the Angular app, the API, and Postgres. The default run types into
 * the widget and does not submit, and it does not approve or publish tickets.
 * PP_ONLY_SUBMISSION=1 submits one unrelated note. PP_SKIP_WIDGET=1 refreshes
 * that inbox row without sending again. PP_ONLY_INSIGHTS=1 saves a full-height
 * insights capture.
 *
 *   cd scripts && npm install && npx playwright install chromium && npm run capture
 *
 * Environment:
 *   PP_BASE_URL   default http://127.0.0.1:4200
 *   PP_EMAIL      default demo@productpilot.dev
 *   PP_PASSWORD   default Demo1234!
 *   PP_OUT        default ../docs/screenshots/portfolio
 *   PP_WIDTH      default 1440
 *   PP_HEIGHT     default 900
 *   PP_SCALE      default 2
 */
import { mkdir } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { chromium, type Locator, type Page } from 'playwright';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const BASE = process.env.PP_BASE_URL ?? 'http://127.0.0.1:4200';
const EMAIL = process.env.PP_EMAIL ?? 'demo@productpilot.dev';
const PASSWORD = process.env.PP_PASSWORD ?? 'Demo1234!';
const OUT = path.resolve(process.env.PP_OUT ?? path.join(HERE, '../docs/screenshots/portfolio'));
const WIDTH = Number(process.env.PP_WIDTH ?? 1440);
const HEIGHT = Number(process.env.PP_HEIGHT ?? 900);
const SCALE = Number(process.env.PP_SCALE ?? 2);

async function settle(page: Page): Promise<void> {
  await page.waitForLoadState('networkidle');
  await page.evaluate(() => document.fonts.ready);
  await page.waitForTimeout(350);
}

async function viewport(page: Page, name: string): Promise<void> {
  const loading = page.getByText(/Loading|Preparing the requirements/);
  if (await loading.count()) {
    await loading.first().waitFor({ state: 'hidden', timeout: 15000 }).catch(() => undefined);
  }
  await settle(page);
  await page.screenshot({ path: path.join(OUT, name), type: 'png', fullPage: false, animations: 'disabled' });
  console.log(name);
}

async function element(locator: Locator, name: string): Promise<void> {
  await locator.waitFor({ state: 'visible' });
  await locator.scrollIntoViewIfNeeded();
  await locator.page().waitForTimeout(200);
  await locator.screenshot({ path: path.join(OUT, name), type: 'png', animations: 'disabled' });
  console.log(name);
}

async function main(): Promise<void> {
  await mkdir(OUT, { recursive: true });
  const browser = await chromium.launch({ headless: true });
  const page = await browser.newPage({
    viewport: { width: WIDTH, height: HEIGHT },
    deviceScaleFactor: SCALE,
  });
  page.setDefaultTimeout(20000);

  if (process.env.PP_ONLY_SUBMISSION === '1') {
    await captureSeparateSubmission(page);
    await browser.close();
    return;
  }

  if (process.env.PP_ONLY_ROADMAP === '1') {
    await page.goto(`${BASE}/login`, { waitUntil: 'networkidle' });
    await page.locator('input[type="email"]').fill(EMAIL);
    await page.locator('input[type="password"]').fill(PASSWORD);
    await page.getByRole('button', { name: 'Sign in' }).click();
    await page.getByRole('heading', { name: 'Dashboard' }).waitFor();
    await page.setViewportSize({ width: 2100, height: 1080 });
    await page.goto(`${BASE}/roadmap`, { waitUntil: 'networkidle' });
    await page.getByRole('heading', { name: 'Roadmap' }).waitFor();
    await page.getByRole('link', { name: 'Bulk report export' }).waitFor();
    await page.addStyleTag({
      content: '.page{max-width:none}.kanban{grid-template-columns:repeat(6,minmax(0,1fr));overflow:visible}',
    });
    await settle(page);
    await viewport(page, '10-roadmap.png');
    await browser.close();
    return;
  }

  if (process.env.PP_ONLY_PRD === '1') {
    await page.goto(`${BASE}/login`, { waitUntil: 'networkidle' });
    await page.locator('input[type="email"]').fill(EMAIL);
    await page.locator('input[type="password"]').fill(PASSWORD);
    await page.getByRole('button', { name: 'Sign in' }).click();
    await page.getByRole('heading', { name: 'Dashboard' }).waitFor();
    await page.goto(`${BASE}/opportunities/e8a5a97d-4bb6-4dc7-9d0a-fb0d24d1ff8c/prd`, { waitUntil: 'networkidle' });
    await page.getByRole('heading', { name: 'Verified customer evidence' }).waitFor();
    const story = page.locator('label.field').filter({ hasText: 'User story' });
    const acceptance = page.locator('label.field.support-copy').filter({ hasText: 'Acceptance criteria' });
    for (const field of [story, acceptance]) {
      await field.locator('textarea').evaluate((area) => {
        const input = area as HTMLTextAreaElement;
        input.style.height = 'auto';
        input.style.height = `${input.scrollHeight + 8}px`;
      });
    }
    await element(story, '08b-prd-story.png');
    await element(acceptance, '08c-prd-acceptance.png');
    await browser.close();
    return;
  }

  if (process.env.PP_ONLY_INSIGHTS === '1') {
    await page.goto(`${BASE}/login`, { waitUntil: 'networkidle' });
    await page.locator('input[type="email"]').fill(EMAIL);
    await page.locator('input[type="password"]').fill(PASSWORD);
    await page.getByRole('button', { name: 'Sign in' }).click();
    await page.getByRole('heading', { name: 'Dashboard' }).waitFor();
    await page.goto(`${BASE}/insights`, { waitUntil: 'networkidle' });
    await page.getByRole('heading', { name: 'Insights' }).waitFor();
    await page.getByText('Mobile navigation').last().waitFor();
    await settle(page);
    await page.locator('.main').screenshot({
      path: path.join(OUT, '05-insights-full.png'),
      type: 'png',
      animations: 'disabled',
    });
    console.log('05-insights-full.png');
    await browser.close();
    return;
  }

  await page.goto(`${BASE}/login`, { waitUntil: 'networkidle' });
  await page.locator('input[type="email"]').fill(EMAIL);
  await page.locator('input[type="password"]').fill(PASSWORD);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await page.getByRole('heading', { name: 'Dashboard' }).waitFor();
  await page.getByText('Bulk report export').first().waitFor();
  await page.evaluate(() => {
    document.querySelectorAll('h2').forEach((heading) => {
      if (heading.textContent?.includes('Eight-week')) heading.closest('article')?.remove();
    });
  });
  await viewport(page, '01-dashboard.png');

  await page.goto(`${BASE}/try/northstar`, { waitUntil: 'networkidle' });
  await page.getByRole('heading', { name: /Reports your finance team/ }).waitFor();
  await page.getByRole('button', { name: 'Feedback' }).click();
  const panel = page.locator('.pp-widget-panel');
  await panel.waitFor();
  await panel.locator('input[name="name"]').fill('Maya Chen');
  await panel.locator('input[name="email"]').fill('maya@lumenhq.com');
  await panel.locator('textarea[name="description"]').fill(
    'I wish I could export multiple reports at once. Downloading them one by one before the Monday meeting is slowing our ops team down.'
  );
  await page.waitForTimeout(200);
  await viewport(page, '02-widget.png');

  await page.goto(`${BASE}/inbox`, { waitUntil: 'networkidle' });
  await page.getByRole('heading', { name: 'Inbox' }).waitFor();
  await page.getByLabel('Search').fill('export');
  await page.getByRole('button', { name: 'Filter' }).click();
  await page.getByRole('link', { name: 'Export several reports at once' }).waitFor();
  await viewport(page, '03-inbox.png');

  await page.getByRole('link', { name: 'Export several reports at once' }).click();
  await page.getByRole('heading', { name: 'Customer words' }).waitFor();
  await page.getByText('Simulated', { exact: true }).waitFor();
  await element(page.locator('article.card').filter({ has: page.getByRole('heading', { name: 'Customer words' }) }), '04a-customer-words.png');
  await element(page.locator('article.card').filter({ has: page.getByRole('heading', { name: 'AI analysis' }) }), '04b-analysis.png');

  await page.goto(`${BASE}/insights`, { waitUntil: 'networkidle' });
  await page.getByRole('heading', { name: 'Insights' }).waitFor();
  await page.getByText('Bulk report export').first().waitFor();
  await viewport(page, '05-insights.png');

  await page.goto(`${BASE}/opportunities`, { waitUntil: 'networkidle' });
  await page.getByRole('heading', { name: 'Opportunities' }).waitFor();
  await page.getByRole('link', { name: 'Bulk report export' }).waitFor();
  await viewport(page, '06-opportunities.png');

  await page.getByRole('link', { name: 'Bulk report export' }).click();
  await page.getByRole('heading', { name: 'Bulk report export' }).waitFor();
  await page.getByRole('heading', { name: 'Why this score' }).waitFor();
  await page.getByText('83.19').first().waitFor();
  await viewport(page, '07-opportunity.png');

  await page.getByRole('link', { name: 'Open PRD' }).click();
  await page.getByRole('heading', { name: 'Verified customer evidence' }).waitFor();
  await page.getByText('I wish I could export multiple reports at once').waitFor();
  await element(page.locator('.quote').first().locator('xpath=ancestor::div[contains(@class,"tight")]'), '08a-prd-evidence.png');
  await element(page.locator('label.field').filter({ hasText: 'User story' }), '08b-prd-story.png');
  await element(page.locator('label.field.support-copy').filter({ hasText: 'Acceptance criteria' }), '08c-prd-acceptance.png');
  const tickets = page.locator('article.card').filter({ has: page.getByRole('heading', { name: 'Engineering tickets' }) });
  await tickets.waitFor();
  await element(tickets, '09-tickets.png');

  await page.setViewportSize({ width: 2100, height: 1080 });
  await page.goto(`${BASE}/roadmap`, { waitUntil: 'networkidle' });
  await page.getByRole('heading', { name: 'Roadmap' }).waitFor();
  await page.getByRole('link', { name: 'Bulk report export' }).waitFor();
  await page.addStyleTag({
    content: '.page{max-width:none}.kanban{grid-template-columns:repeat(6,minmax(0,1fr));overflow:visible}',
  });
  await page.waitForTimeout(200);
  await viewport(page, '10-roadmap.png');

  const score = await page.getByRole('link', { name: 'Bulk report export' }).locator('xpath=..').textContent();
  console.log('roadmap card context:', (score ?? '').replace(/\s+/g, ' ').trim());

  if (process.env.PP_CAPTURE_SUBMISSION === '1') {
    await captureSeparateSubmission(page);
  }
  await browser.close();
}

/**
 * Optional. Submits one unrelated feature request so the widget confirmation
 * and inbox row can be captured. It is not about report export, and it is not
 * linked to the Bulk report export opportunity. Set PP_CAPTURE_SUBMISSION=1.
 * Running it again after 15 minutes creates another copy of the same note.
 */
export async function captureSeparateSubmission(page: Page): Promise<void> {
  const name = 'Nora Pell';
  const email = 'nora.pell@harborlane.example';
  const body = 'Please add a keyboard shortcut that jumps to a saved customer. I keep scrolling the customer list to find the same accounts.';
  if (process.env.PP_SKIP_WIDGET !== '1') {
    await page.goto(`${BASE}/try/northstar`, { waitUntil: 'networkidle' });
    await page.getByRole('heading', { name: /Reports your finance team/ }).waitFor();
    await page.getByRole('button', { name: 'Feedback' }).click();
    const panel = page.locator('.pp-widget-panel');
    await panel.waitFor();
    await panel.locator('select[name="kind"]').selectOption('FEATURE_REQUEST');
    await panel.locator('input[name="name"]').fill(name);
    await panel.locator('input[name="email"]').fill(email);
    await panel.locator('textarea[name="description"]').fill(body);
    await page.waitForTimeout(200);
    await element(panel, '02a-widget-filled.png');
    await panel.locator('button[type="submit"]').click();
    await panel.getByText(/Thanks\./).waitFor();
    await page.waitForTimeout(200);
    await element(panel, '02b-widget-success.png');
  }

  await page.goto(`${BASE}/login`, { waitUntil: 'networkidle' });
  await page.locator('input[type="email"]').fill(EMAIL);
  await page.locator('input[type="password"]').fill(PASSWORD);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await page.getByRole('heading', { name: 'Dashboard' }).waitFor();
  await page.goto(`${BASE}/inbox`, { waitUntil: 'networkidle' });
  await page.getByRole('heading', { name: 'Inbox' }).waitFor();
  await page.getByLabel('Search').fill('keyboard shortcut');
  await page.getByRole('button', { name: 'Filter' }).click();
  const row = page.locator('tr', { hasText: 'Nora Pell' });
  await row.waitFor();
  await element(page.locator('table').filter({ hasText: 'Nora Pell' }), '03b-submitted-inbox.png');

  await page.goto(`${BASE}/opportunities`, { waitUntil: 'networkidle' });
  await page.getByRole('link', { name: 'Bulk report export' }).click();
  await page.getByText('83.19').first().waitFor();
  const header = await page.locator('body').innerText();
  const scoreLine = header.split('\n').find((line) => line.includes('83.19') || line.includes('submissions'));
  console.log('opportunity still:', (scoreLine ?? '').replace(/\s+/g, ' ').trim());
}

main().catch((error: unknown) => {
  console.error(error);
  process.exit(1);
});
