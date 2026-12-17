const { test, expect } = require('@playwright/test');

const BASE_URL = 'http://localhost:5173';

function trackErrors(page, options = {}) {
  const consoleErrors = [];
  const pageErrors = [];
  const networkErrors = [];
  let allowMissingBoardProbe = Boolean(options.allowMissingBoardProbe);
  let pendingMissingBoardConsole404s = 0;

  page.on('console', (msg) => {
    if (msg.type() !== 'error') return;
    const text = msg.text();
    if (
      allowMissingBoardProbe &&
      pendingMissingBoardConsole404s > 0 &&
      /Failed to load resource:.*404/.test(text)
    ) {
      pendingMissingBoardConsole404s -= 1;
      return;
    }
    consoleErrors.push(text);
  });

  page.on('pageerror', (err) => pageErrors.push(err.message));

  page.on('response', (res) => {
    if (res.status() < 400) return;
    if (
      allowMissingBoardProbe &&
      res.status() === 404 &&
      /\/api\/trousseau\/boards\/mine$/.test(res.url())
    ) {
      pendingMissingBoardConsole404s += 1;
      return;
    }
    networkErrors.push(`${res.status()} ${res.url()}`);
  });

  return {
    consoleErrors,
    pageErrors,
    networkErrors,
    disableMissingBoardProbe() {
      allowMissingBoardProbe = false;
      pendingMissingBoardConsole404s = 0;
    },
  };
}

async function loginAsCustomer(page) {
  await page.goto(`${BASE_URL}/login`);
  await page.getByPlaceholder('email@example.com').fill('customer@sareekart.com');
  await page.getByPlaceholder('••••••••').fill('customer123');
  await page.getByRole('button', { name: /sign in/i }).click();
  await page.waitForURL((url) => !url.pathname.endsWith('/login'), { timeout: 15000 });
}

async function archiveExistingCustomerBoard(request) {
  const loginRes = await request.post(`${BASE_URL}/api/auth/login`, {
    data: { email: 'customer@sareekart.com', password: 'customer123' },
  });
  if (!loginRes.ok()) return;
  const loginBody = await loginRes.json();
  const token = loginBody?.data?.token;
  if (!token) return;

  const boardRes = await request.get(`${BASE_URL}/api/trousseau/boards/mine`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  if (!boardRes.ok()) return;
  const boardBody = await boardRes.json();
  const boardId = boardBody?.data?.id;
  if (boardId) {
    await request.delete(`${BASE_URL}/api/trousseau/boards/${boardId}`, {
      headers: { Authorization: `Bearer ${token}` },
    });
  }
}

test.describe.serial('SareeKart Trousseau Studio E2E', () => {
  test.beforeEach(async ({ request }) => {
    await archiveExistingCustomerBoard(request);
  });

  test.afterEach(async ({ request }) => {
    await archiveExistingCustomerBoard(request);
  });

  test('Unauthenticated access to /trousseau redirects to /login', async ({ page }) => {
    const errors = trackErrors(page);

    await page.goto(`${BASE_URL}/trousseau`);
    await expect(page).toHaveURL(/\/login\?redirect=%2Ftrousseau/, { timeout: 8000 });
    await expect(page.getByRole('button', { name: /sign in/i })).toBeVisible();

    expect(errors.consoleErrors).toEqual([]);
    expect(errors.pageErrors).toEqual([]);
    expect(errors.networkErrors).toEqual([]);
  });

  test('Customer can create board, add ceremony & saree, persist across reload, stream SSE, and collaborate via shared link', async ({
    page,
    browser,
    context,
  }) => {
    await context.grantPermissions(['clipboard-read', 'clipboard-write']);
    const runId = Date.now();
    const boardTitle = `E2E Royal Trousseau ${runId}`;
    const ceremonyName = `Haldi Ceremony ${runId}`;

    // Empty-studio mount checks GET /api/trousseau/boards/mine -> expected 404 before a board exists
    const errors = trackErrors(page, { allowMissingBoardProbe: true });

    await loginAsCustomer(page);
    await page.goto(`${BASE_URL}/trousseau`);

    await expect(
      page.getByRole('heading', { name: /Collaborative Bridal Trousseau Studio/i })
    ).toBeVisible({ timeout: 10000 });

    // Only expected 404 empty-board probe(s) on /api/trousseau/boards/mine allowed before board creation
    expect(errors.consoleErrors).toEqual([]);
    expect(errors.pageErrors).toEqual([]);
    expect(errors.networkErrors).toEqual([]);
    errors.disableMissingBoardProbe();

    // Strict zero-4xx/5xx & zero-console assertions for all subsequent studio operations
    const strictErrors = errors;

    // 1. Create a new trousseau board
    await page.getByRole('button', { name: /Create Your Trousseau Board/i }).click();
    await page.getByPlaceholder(/Priya's Wedding Trousseau/i).fill(boardTitle);
    await page.getByPlaceholder(/e\.g\. 150000/i).fill('180000');
    await page.getByRole('button', { name: /Launch Studio/i }).click();

    await expect(page.getByRole('heading', { name: boardTitle })).toBeVisible({ timeout: 10000 });
    await expect(page.getByText('Wedding Day (Muhurtham)').first()).toBeVisible({ timeout: 8000 });

    // 2. Verify SSE stream connects with Bearer auth and renders Live Sync
    await expect(page.getByText('Live Sync', { exact: true })).toBeVisible({ timeout: 10000 });

    // 3. Add a custom ceremony
    await page.getByRole('button', { name: /New Ceremony/i }).click();
    await page.getByPlaceholder(/Traditional Muhurtham, Haldi Brunch/i).fill(ceremonyName);
    await page.locator('select').selectOption('HALDI');
    await page.getByPlaceholder(/Yellow & gold dress code/i).fill('Marigold silk drape lookbook');
    await page.getByRole('button', { name: /Create Ceremony/i }).click();

    await expect(page.getByRole('heading', { name: ceremonyName, exact: true })).toBeVisible({ timeout: 8000 });

    // 4. Add a catalog saree product to the new ceremony
    await page.getByRole('button', { name: /Add Saree|Browse & Pin Sarees/i }).first().click();
    await expect(page.getByText(/Select Saree from Catalog/i)).toBeVisible({ timeout: 8000 });

    const selectableProduct = page
      .locator('.cursor-pointer')
      .filter({ hasText: '₹' })
      .first();
    await expect(selectableProduct).toBeVisible({ timeout: 10000 });
    const productTitleRaw = await selectableProduct.locator('p').first().textContent();
    const productName = (productTitleRaw || '').trim();
    expect(productName.length).toBeGreaterThan(0);

    await selectableProduct.click();
    await expect(page.getByText(/^Selected:/i)).toBeVisible({ timeout: 5000 });
    await page
      .getByPlaceholder(/For morning muhurtham/i)
      .fill('Pair with antique gold temple bangles');
    await page.getByRole('button', { name: 'Pin Saree', exact: true }).click();

    await expect(page.getByRole('heading', { name: productName }).first()).toBeVisible({
      timeout: 8000,
    });

    // 5. Reload and confirm board, ceremony, item, and SSE Live Sync persist
    await page.reload();
    await expect(page.getByRole('heading', { name: boardTitle })).toBeVisible({ timeout: 10000 });
    await expect(page.getByText('Live Sync', { exact: true })).toBeVisible({ timeout: 10000 });

    await page.getByText(ceremonyName, { exact: true }).first().click();
    await expect(page.getByRole('heading', { name: ceremonyName, exact: true })).toBeVisible({ timeout: 8000 });
    await expect(page.getByRole('heading', { name: productName }).first()).toBeVisible({
      timeout: 8000,
    });
    await expect(page.getByText(/Pair with antique gold temple bangles/)).toBeVisible();

    // 6. Invite a collaborator and capture the generated share token
    await page.getByRole('button', { name: /Family & Voting/i }).click();
    await page.getByPlaceholder(/Full Name \(e\.g\. Amma/i).fill('Amma E2E');

    const collabResponsePromise = page.waitForResponse(
      (res) =>
        res.url().includes('/api/trousseau/boards/') &&
        res.url().endsWith('/collaborators') &&
        res.request().method() === 'POST'
    );
    await page.getByRole('button', { name: /Generate Private Voting Link/i }).click();
    const collabRes = await collabResponsePromise;
    expect(collabRes.status()).toBe(201);
    const collabPayload = await collabRes.json();
    const shareToken = collabPayload?.data?.shareToken;
    expect(typeof shareToken).toBe('string');
    expect(shareToken.length).toBeGreaterThanOrEqual(32);

    await expect(page.getByText('Amma E2E', { exact: true })).toBeVisible();
    await page.getByRole('button', { name: /Copy Link/i }).first().click();
    await expect(page.getByText('Copied!')).toBeVisible({ timeout: 3000 });
    await page.getByRole('button', { name: 'Done', exact: true }).click();

    // Baseline vote count on owner's board before family vote
    const ownerLoveBtn = page.getByTitle('Love this look').first();
    await expect(ownerLoveBtn).toHaveText('0');

    // 7. Open shared link in a fresh unauthenticated context and vote
    const guestContext = await browser.newContext();
    const guestPage = await guestContext.newPage();
    const guestErrors = trackErrors(guestPage);

    try {
      await guestPage.goto(`${BASE_URL}/trousseau/share/${shareToken}`);
      await expect(guestPage.getByText('Family Collaboration & Voting')).toBeVisible({
        timeout: 10000,
      });
      await expect(guestPage.getByRole('heading', { name: boardTitle })).toBeVisible();

      await guestPage.getByRole('button', { name: new RegExp(ceremonyName) }).click();
      await expect(guestPage.getByRole('heading', { name: productName }).first()).toBeVisible({
        timeout: 8000,
      });

      const guestLoveBtn = guestPage.getByTitle('Love this look').first();
      await guestLoveBtn.click();
      await expect(guestLoveBtn).toHaveText('1', { timeout: 8000 });

      // 8. Verify live SSE VOTE_CAST update arrives on the owner's open studio tab without reload
      await expect(ownerLoveBtn).toHaveText('1', { timeout: 8000 });

      expect(guestErrors.consoleErrors).toEqual([]);
      expect(guestErrors.pageErrors).toEqual([]);
      expect(guestErrors.networkErrors).toEqual([]);
    } finally {
      await guestContext.close();
    }

    // 9. Clean up via UI Archive action and confirm clean empty state
    page.once('dialog', (dialog) => dialog.accept());
    await page.getByTitle('Archive board').click();
    await expect(
      page.getByRole('heading', { name: /Collaborative Bridal Trousseau Studio/i })
    ).toBeVisible({ timeout: 10000 });

    expect(strictErrors.networkErrors).toEqual([]);
    expect(strictErrors.consoleErrors).toEqual([]);
    expect(strictErrors.pageErrors).toEqual([]);
  });
});
