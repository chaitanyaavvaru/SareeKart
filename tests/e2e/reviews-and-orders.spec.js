const { test, expect } = require('@playwright/test');

const BASE_URL = 'http://localhost:5173';
const INLINE_SAREE_SVG =
  'data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHdpZHRoPSIxIiBoZWlnaHQ9IjEiPjxyZWN0IHdpZHRoPSIxIiBoZWlnaHQ9IjEiIGZpbGw9IiMzQTEwMjgiLz48L3N2Zz4=';

function trackErrors(page) {
  const consoleErrors = [];
  const pageErrors = [];
  const networkErrors = [];

  page.on('console', (msg) => {
    if (msg.type() === 'error') consoleErrors.push(msg.text());
  });
  page.on('pageerror', (err) => pageErrors.push(err.message));
  page.on('response', (res) => {
    if (res.status() >= 400) networkErrors.push(`${res.status()} ${res.url()}`);
  });

  return { consoleErrors, pageErrors, networkErrors };
}

function assertNoErrors(errors, label = 'page') {
  expect(errors.consoleErrors, `${label} console errors`).toEqual([]);
  expect(errors.pageErrors, `${label} page errors`).toEqual([]);
  expect(errors.networkErrors, `${label} network 4xx/5xx errors`).toEqual([]);
}

async function loginThroughUi(page, email, password) {
  await page.goto(`${BASE_URL}/login`);
  await page.getByPlaceholder('email@example.com').fill(email);
  await page.getByPlaceholder('••••••••').fill(password);
  await page.getByRole('button', { name: /sign in/i }).click();
  await page.waitForURL((url) => !url.pathname.endsWith('/login'), { timeout: 15000 });
}

async function apiLogin(request, email, password) {
  const res = await request.post(`${BASE_URL}/api/auth/login`, {
    data: { email, password },
  });
  expect(res.ok(), `API login failed for ${email}`).toBeTruthy();
  const body = await res.json();
  return body.data.token;
}

async function registerCustomer(request, { firstName, lastName, email, password, phone }) {
  const res = await request.post(`${BASE_URL}/api/auth/register`, {
    data: { firstName, lastName, email, password, phone },
  });
  expect(res.ok(), `Customer registration failed for ${email}`).toBeTruthy();
  const body = await res.json();
  return {
    token: body.data.token,
    user: body.data.user,
    email,
    password,
  };
}

async function createIsolatedProduct(request, adminToken, runId) {
  const catRes = await request.get(`${BASE_URL}/api/categories`);
  let categoryId = 1;
  if (catRes.ok()) {
    const catBody = await catRes.json();
    const list = catBody?.data || [];
    if (Array.isArray(list) && list.length > 0) {
      categoryId = list[list.length - 1].id;
    }
  }

  const res = await request.post(`${BASE_URL}/api/admin/products`, {
    headers: { Authorization: `Bearer ${adminToken}` },
    data: {
      name: `E2E Heritage Kanchipuram ${runId}`,
      description: 'Isolated E2E test handloom silk saree for V15 reviews and V16 returns verification.',
      shortDescription: 'Pure mulberry silk with antique zari border',
      basePrice: 6500,
      categoryId,
      fabric: 'Kanchipuram Silk',
      occasion: 'Wedding',
      sku: `E2E-REV-${runId}`,
      active: true,
      featured: false,
      images: [
        {
          url: INLINE_SAREE_SVG,
          altText: 'E2E Saree Preview',
          isPrimary: true,
          sortOrder: 0,
        },
      ],
      variants: [
        {
          size: 'Free Size',
          color: 'Royal Maroon',
          stockQuantity: 25,
          priceAdjustment: 0,
          sku: `E2E-VAR-${runId}`,
          active: true,
        },
      ],
    },
  });
  expect(res.ok(), 'Admin product creation failed').toBeTruthy();
  const body = await res.json();
  return body.data;
}

async function cleanupReviewsForProduct(request, adminToken, productId) {
  const res = await request.get(`${BASE_URL}/api/products/${productId}/reviews`);
  if (!res.ok()) return;
  const body = await res.json();
  const list = body?.data || [];
  for (const review of list) {
    await request.delete(`${BASE_URL}/api/admin/reviews/${review.id}`, {
      headers: { Authorization: `Bearer ${adminToken}` },
    });
  }
}

async function createPendingCodOrderViaApi(request, customerToken, productId, recipientName) {
  const cartRes = await request.post(`${BASE_URL}/api/cart/items`, {
    headers: { Authorization: `Bearer ${customerToken}` },
    data: { productId, quantity: 1 },
  });
  expect(cartRes.ok(), 'Cart add item failed').toBeTruthy();

  const orderRes = await request.post(`${BASE_URL}/api/orders`, {
    headers: { Authorization: `Bearer ${customerToken}` },
    data: {
      paymentMethod: 'COD',
      shippingAddress: {
        fullName: recipientName,
        phone: '9876543210',
        streetAddress: '42 Weaver Guild Lane',
        city: 'Chennai',
        state: 'Tamil Nadu',
        pincode: '600001',
        country: 'India',
      },
    },
  });
  expect(orderRes.ok(), 'COD order creation failed').toBeTruthy();
  const orderBody = await orderRes.json();
  return orderBody.data;
}

test.describe.serial('SareeKart V15 Reviews & V16 Shipment Tracking / Returns E2E', () => {
  const runId = Date.now();
  let adminToken;
  let testProduct;
  let reviewerA;
  let buyerB;

  test.beforeAll(async ({ request }) => {
    adminToken = await apiLogin(request, 'admin@sareekart.com', 'admin123');
    testProduct = await createIsolatedProduct(request, adminToken, runId);
    reviewerA = await registerCustomer(request, {
      firstName: 'Aarav',
      lastName: 'Mehta',
      email: `e2e.reva.${runId}@sareekart.com`,
      password: 'Password123!',
      phone: '9811111111',
    });
    buyerB = await registerCustomer(request, {
      firstName: 'Priya',
      lastName: 'Nair',
      email: `e2e.buyerb.${runId}@sareekart.com`,
      password: 'Password123!',
      phone: '9822222222',
    });
  });

  test.afterAll(async ({ request }) => {
    if (adminToken && testProduct?.id) {
      await cleanupReviewsForProduct(request, adminToken, testProduct.id);
      await request.delete(`${BASE_URL}/api/admin/products/${testProduct.id}`, {
        headers: { Authorization: `Bearer ${adminToken}` },
      });
    }
  });

  test('Unauthenticated review/wishlist guards and unpurchased review submission persist cleanly', async ({ browser }) => {
    // 1. Unauthenticated PDP guards
    const guestContext = await browser.newContext();
    const guestPage = await guestContext.newPage();
    const guestErrors = trackErrors(guestPage);

    try {
      await guestPage.goto(`${BASE_URL}/products/${testProduct.id}`);
      await expect(guestPage.getByRole('heading', { level: 1, name: testProduct.name })).toBeVisible({ timeout: 10000 });
      await expect(guestPage.getByText('Customer Appreciations (0)')).toBeVisible();
      await expect(guestPage.getByText(/No reviews have been written for this masterpiece yet/i)).toBeVisible();
      await expect(guestPage.getByText(/You must be signed in to leave reviews and appreciations/i)).toBeVisible();
      await expect(guestPage.getByRole('link', { name: 'Login Account' })).toHaveAttribute('href', '/login');

      // Wishlist click triggers non-blocking toast instead of native alert
      await guestPage.getByTitle('Add to Wishlist').click();
      await expect(
        guestPage.getByRole('status').filter({ hasText: 'Please login to manage your wishlist.' })
      ).toBeVisible({ timeout: 5000 });

      assertNoErrors(guestErrors, 'guest PDP');
    } finally {
      await guestContext.close();
    }

    // 2. Unpurchased customer submits validation error then valid 4-star review
    const reviewerContext = await browser.newContext();
    const reviewerPage = await reviewerContext.newPage();
    const reviewerErrors = trackErrors(reviewerPage);

    try {
      await loginThroughUi(reviewerPage, reviewerA.email, reviewerA.password);
      await reviewerPage.goto(`${BASE_URL}/products/${testProduct.id}`);
      await expect(reviewerPage.getByRole('heading', { name: 'Share Your Experience' })).toBeVisible({ timeout: 10000 });

      // Empty comment validation guard runs client-side with zero 4xx requests
      await reviewerPage.getByRole('button', { name: 'Post Appreciation' }).click();
      await expect(reviewerPage.getByText('Please enter review comments.')).toBeVisible({ timeout: 5000 });

      // Whitespace-only comment validation guard
      await reviewerPage.getByPlaceholder(/Tell us about the drape/i).fill('   ');
      await reviewerPage.getByRole('button', { name: 'Post Appreciation' }).click();
      await expect(reviewerPage.getByText('Please enter review comments.')).toBeVisible();

      // Submit valid 4-star unverified review
      await reviewerPage.getByRole('button', { name: 'Rate 4 stars' }).click();
      await reviewerPage.getByPlaceholder(/Masterpiece drape/i).fill('Crisp zari border');
      await reviewerPage.getByPlaceholder(/Tell us about the drape/i).fill('Lustrous drape and balanced weight.');
      await reviewerPage.getByRole('button', { name: 'Post Appreciation' }).click();

      await expect(
        reviewerPage.getByRole('status').filter({ hasText: 'Review submitted successfully' })
      ).toBeVisible({ timeout: 6000 });

      await expect(reviewerPage.getByText('Customer Appreciations (1)')).toBeVisible({ timeout: 8000 });
      await expect(reviewerPage.getByText('4.0', { exact: true }).first()).toBeVisible();
      await expect(reviewerPage.getByText('1 rating', { exact: true })).toBeVisible();
      await expect(reviewerPage.getByText('Aarav Mehta', { exact: true })).toBeVisible();
      await expect(reviewerPage.getByText('Crisp zari border', { exact: true })).toBeVisible();
      await expect(reviewerPage.getByText('"Lustrous drape and balanced weight."')).toBeVisible();
      await expect(reviewerPage.getByText('Verified Buyer')).toHaveCount(0);
      await expect(reviewerPage.getByTitle('Delete review')).toBeVisible();

      // Verify persistence across reload
      await reviewerPage.reload();
      await expect(reviewerPage.getByText('Customer Appreciations (1)')).toBeVisible({ timeout: 10000 });
      await expect(reviewerPage.getByText('4.0', { exact: true }).first()).toBeVisible();
      await expect(reviewerPage.getByText('Aarav Mehta', { exact: true })).toBeVisible();
      await expect(reviewerPage.getByText('Verified Buyer')).toHaveCount(0);

      assertNoErrors(reviewerErrors, 'reviewerA PDP');
    } finally {
      await reviewerContext.close();
    }
  });

  test('Customer checkout & cancel, admin shipment tracking, delivery, return request, and return approval work end-to-end', async ({
    browser,
    request,
  }) => {
    const buyerContext = await browser.newContext();
    await buyerContext.grantPermissions(['clipboard-read', 'clipboard-write']);
    const buyerPage = await buyerContext.newPage();
    const buyerErrors = trackErrors(buyerPage);

    const adminContext = await browser.newContext();
    const adminPage = await adminContext.newPage();
    const adminErrors = trackErrors(adminPage);

    try {
      // 1. Seed a pending COD order and verify UI Cancel Order (POST /api/orders/{id}/cancel) + toast
      const cancelOrder = await createPendingCodOrderViaApi(request, buyerB.token, testProduct.id, 'Priya Cancel');
      await loginThroughUi(buyerPage, buyerB.email, buyerB.password);
      await buyerPage.goto(`${BASE_URL}/orders`);
      await expect(buyerPage.getByText(`#SK-2026-${cancelOrder.id}`)).toBeVisible({ timeout: 10000 });

      buyerPage.once('dialog', (dialog) => dialog.accept());
      await buyerPage.getByRole('button', { name: /Cancel Order/i }).first().click();

      await expect(
        buyerPage.getByRole('status').filter({ hasText: 'Order cancelled successfully' })
      ).toBeVisible({ timeout: 6000 });
      await expect(buyerPage.getByText(/This order was cancelled on/i)).toBeVisible({ timeout: 8000 });

      // 2. Place a real COD order via Storefront -> Cart -> Checkout UI
      await buyerPage.goto(`${BASE_URL}/products/${testProduct.id}`);
      const addBagBtn = buyerPage.getByRole('button', { name: /add to shopping bag/i });
      await expect(addBagBtn).toBeEnabled({ timeout: 10000 });
      await addBagBtn.click();

      await expect(buyerPage.getByText('Added to Your Collection')).toBeVisible({ timeout: 5000 });
      await buyerPage.getByRole('button', { name: /view cart/i }).click();
      const addressesLoaded = buyerPage.waitForResponse(
        (res) => res.url().includes('/api/addresses') && res.request().method() === 'GET'
      );
      await buyerPage.getByRole('button', { name: /proceed to checkout/i }).click();

      await expect(buyerPage).toHaveURL(/\/checkout/);
      await expect(buyerPage.getByRole('heading', { name: /delivery information/i })).toBeVisible({ timeout: 10000 });
      await addressesLoaded;

      const deliverSavedBtn = buyerPage.getByRole('button', { name: /deliver here & proceed/i });
      const proceedNewBtn = buyerPage.getByRole('button', { name: /proceed to payment/i });
      await expect(deliverSavedBtn.or(proceedNewBtn)).toBeVisible({ timeout: 5000 });
      if (await deliverSavedBtn.isVisible()) {
        await deliverSavedBtn.click();
      } else {
        await buyerPage.getByPlaceholder("Recipient's full name").fill('Priya Nair');
        await buyerPage.getByPlaceholder('10-digit mobile number').fill('9822222222');
        await buyerPage.getByPlaceholder(/Flat\/House number/i).fill('24 Silk Weavers Avenue');
        await buyerPage.getByPlaceholder('City name').fill('Chennai');
        await buyerPage.getByPlaceholder('State name').fill('Tamil Nadu');
        await buyerPage.getByPlaceholder('6-digit PIN').fill('600001');
        await buyerPage.getByRole('button', { name: /proceed to payment/i }).click();
      }

      await expect(buyerPage.getByRole('heading', { name: /select payment method/i })).toBeVisible({ timeout: 8000 });
      await expect(buyerPage.getByText('Cash on Delivery')).toBeVisible();
      await buyerPage.getByRole('button', { name: /place order/i }).click();

      await expect(buyerPage.getByRole('heading', { name: 'Order Placed Successfully!' })).toBeVisible({ timeout: 10000 });
      const placedOrderText = await buyerPage.getByText(/^#SK-2026-\d+$/).first().textContent();
      const orderId = (placedOrderText || '').replace('#SK-2026-', '').trim();
      expect(Number(orderId)).toBeGreaterThan(0);

      // 3. Verify customer /orders view renders PENDING order without return button yet
      await buyerPage.goto(`${BASE_URL}/orders`);
      const customerOrderCard = buyerPage
        .locator('div.rounded-3xl')
        .filter({ has: buyerPage.getByText(`#SK-2026-${orderId}`, { exact: true }) })
        .first();
      await expect(customerOrderCard).toBeVisible({ timeout: 10000 });
      await expect(customerOrderCard.getByText('PENDING', { exact: true })).toBeVisible();
      await expect(customerOrderCard.getByRole('button', { name: /Request Return \/ Exchange/i })).toHaveCount(0);

      // 4. Admin opens ManageOrders, checks tracking validation toasts (role="alert"), then saves tracking
      await loginThroughUi(adminPage, 'admin@sareekart.com', 'admin123');
      await adminPage.goto(`${BASE_URL}/admin/orders`);
      await expect(adminPage.getByRole('heading', { name: 'Manage Orders' })).toBeVisible({ timeout: 10000 });

      const adminOrderRow = adminPage.locator('tbody tr').filter({
        has: adminPage.locator('td').first().getByText(`#SK-2026-${orderId}`, { exact: true }),
      });
      await expect(adminOrderRow).toBeVisible({ timeout: 10000 });

      await adminOrderRow.getByRole('button', { name: /\+ Tracking/i }).click();
      await expect(adminPage.getByRole('heading', { name: 'Shipment & Tracking' })).toBeVisible({ timeout: 5000 });

      // Empty tracking number triggers warning toast (role="alert") without network call
      await adminPage.getByRole('button', { name: /Save Tracking & Dispatch/i }).click();
      await expect(
        adminPage.getByRole('alert').filter({ hasText: 'Tracking number is required' })
      ).toBeVisible({ timeout: 5000 });

      // Invalid tracking URL triggers warning toast (role="alert")
      const awb = `DLV-E2E-${runId}`;
      const trackingUrl = `https://www.delhivery.com/track/package/${awb}`;
      await adminPage.getByPlaceholder('e.g. BD-98231029').fill(awb);
      await adminPage.getByPlaceholder('https://www.bluedart.com/track/...').fill('invalid-tracking-url');
      await adminPage.getByRole('button', { name: /Save Tracking & Dispatch/i }).click();
      await expect(
        adminPage.getByRole('alert').filter({ hasText: 'Please enter a valid tracking URL' })
      ).toBeVisible({ timeout: 5000 });

      // Valid shipment update transitions PENDING -> SHIPPED with status toast
      await adminPage.locator('form select').first().selectOption('Delhivery');
      await adminPage.getByPlaceholder('https://www.bluedart.com/track/...').fill(trackingUrl);
      await adminPage.getByRole('button', { name: /Save Tracking & Dispatch/i }).click();

      await expect(
        adminPage.getByRole('status').filter({ hasText: 'Shipment tracking updated successfully' })
      ).toBeVisible({ timeout: 6000 });
      await expect(adminOrderRow.locator('select')).toHaveValue('SHIPPED', { timeout: 8000 });
      await expect(adminOrderRow.getByRole('button', { name: 'Tracking', exact: true })).toBeVisible();

      // 5. Customer sees live shipment tracking details on /orders
      await buyerPage.reload();
      await expect(customerOrderCard.getByText('SHIPPED', { exact: true })).toBeVisible({ timeout: 10000 });
      await expect(customerOrderCard.getByText('Delhivery', { exact: true })).toBeVisible();
      await expect(customerOrderCard.getByText(`AWB: ${awb}`, { exact: true })).toBeVisible();
      const trackingLink = customerOrderCard.getByRole('link', { name: /Live Courier Tracking/i });
      await expect(trackingLink).toHaveAttribute('href', trackingUrl);
      await customerOrderCard.getByTitle('Copy Tracking Number').click();
      // Still not eligible for return until DELIVERED
      await expect(customerOrderCard.getByRole('button', { name: /Request Return \/ Exchange/i })).toHaveCount(0);

      // 6. Admin marks order DELIVERED
      await adminOrderRow.locator('select').selectOption('DELIVERED');
      await expect(
        adminPage.getByRole('status').filter({ hasText: 'Order status updated to DELIVERED' })
      ).toBeVisible({ timeout: 6000 });
      await expect(adminOrderRow.locator('select')).toHaveValue('DELIVERED');

      // 7. Customer opens Return Request modal on DELIVERED order and submits
      await buyerPage.reload();
      await expect(customerOrderCard.getByText('DELIVERED', { exact: true })).toBeVisible({ timeout: 10000 });
      const requestReturnBtn = customerOrderCard.getByRole('button', { name: /Request Return \/ Exchange/i });
      await expect(requestReturnBtn).toBeVisible();
      await requestReturnBtn.click();

      await expect(buyerPage.getByRole('heading', { name: 'Request Return / Exchange' })).toBeVisible({ timeout: 5000 });
      await buyerPage.locator('form select').selectOption('DEFECTIVE_PRODUCT');
      await buyerPage.getByPlaceholder(/Please describe any issues/i).fill('Loose gold zari thread along the border hem.');
      await buyerPage.getByRole('button', { name: 'Submit Return Request' }).click();

      await expect(
        buyerPage.getByRole('status').filter({ hasText: 'Return request submitted successfully' })
      ).toBeVisible({ timeout: 6000 });
      await expect(customerOrderCard.getByText('Return Request Under Review')).toBeVisible({ timeout: 8000 });
      await expect(customerOrderCard.getByText(/Reason: DEFECTIVE PRODUCT/)).toBeVisible();
      await expect(customerOrderCard.getByRole('button', { name: /Request Return \/ Exchange/i })).toHaveCount(0);

      // Confirm return banner persists on reload
      await buyerPage.reload();
      await expect(customerOrderCard.getByText('Return Request Under Review')).toBeVisible({ timeout: 10000 });

      // 8. Admin reviews return request and approves with notes
      await adminPage.reload();
      const reviewReturnBtn = adminOrderRow.getByRole('button', { name: /Review Return/i });
      await expect(reviewReturnBtn).toBeVisible({ timeout: 10000 });
      await reviewReturnBtn.click();

      await expect(adminPage.getByRole('heading', { name: 'Review Customer Return Request' })).toBeVisible({ timeout: 5000 });
      await expect(adminPage.getByText('DEFECTIVE PRODUCT')).toBeVisible();
      await expect(adminPage.getByText('"Loose gold zari thread along the border hem."')).toBeVisible();
      await adminPage.getByRole('button', { name: /Approve Return/i }).click();
      await adminPage
        .getByPlaceholder(/Courier partner BlueDart will pick up tomorrow/i)
        .fill('BlueDart pickup scheduled tomorrow 10 AM');
      await adminPage.getByRole('button', { name: 'Submit Decision' }).click();

      await expect(
        adminPage.getByRole('status').filter({ hasText: 'Return request approved' })
      ).toBeVisible({ timeout: 6000 });
      await expect(adminOrderRow.getByRole('button', { name: /Review Return/i })).toHaveCount(0);

      // 9. Customer sees approved return decision & admin notes
      await buyerPage.reload();
      await expect(customerOrderCard.getByText('Return Approved — Pickup Scheduled')).toBeVisible({ timeout: 10000 });
      await expect(
        customerOrderCard.getByText(/Reason: DEFECTIVE PRODUCT • Note: BlueDart pickup scheduled tomorrow 10 AM/)
      ).toBeVisible();

      assertNoErrors(buyerErrors, 'buyer orders/checkout');
      assertNoErrors(adminErrors, 'admin orders');
    } finally {
      await adminContext.close();
      await buyerContext.close();
    }
  });

  test('Verified buyer submits review, ownership delete guards hold, and rating summary recalculates on deletion', async ({
    browser,
  }) => {
    // 1. Verified buyer (Priya Nair, who completed purchase in previous step) submits 5-star review
    const buyerContext = await browser.newContext();
    const buyerPage = await buyerContext.newPage();
    const buyerErrors = trackErrors(buyerPage);

    try {
      await loginThroughUi(buyerPage, buyerB.email, buyerB.password);
      await buyerPage.goto(`${BASE_URL}/products/${testProduct.id}`);

      await expect(buyerPage.getByText('Customer Appreciations (1)')).toBeVisible({ timeout: 10000 });
      await expect(buyerPage.getByText('Aarav Mehta', { exact: true })).toBeVisible();
      // Non-owner guard: buyerB must not see delete button on Aarav's review
      await expect(buyerPage.getByTitle('Delete review')).toHaveCount(0);

      await buyerPage.getByRole('button', { name: 'Rate 5 stars' }).click();
      await buyerPage.getByPlaceholder(/Masterpiece drape/i).fill('Heirloom Silk Precision');
      await buyerPage.getByPlaceholder(/Tell us about the drape/i).fill('Verified zari craftsmanship arrived safely.');
      await buyerPage.getByRole('button', { name: 'Post Appreciation' }).click();

      await expect(
        buyerPage.getByRole('status').filter({ hasText: 'Review submitted successfully' })
      ).toBeVisible({ timeout: 6000 });

      await expect(buyerPage.getByText('Customer Appreciations (2)')).toBeVisible({ timeout: 8000 });
      await expect(buyerPage.getByText('4.5', { exact: true }).first()).toBeVisible();
      await expect(buyerPage.getByText('2 ratings', { exact: true })).toBeVisible();
      await expect(buyerPage.getByText('Priya Nair', { exact: true })).toBeVisible();
      await expect(buyerPage.getByText('Verified Buyer')).toHaveCount(1);
      // Only 1 delete button visible (Priya's own review, not Aarav's)
      await expect(buyerPage.getByTitle('Delete review')).toHaveCount(1);

      await buyerPage.reload();
      await expect(buyerPage.getByText('4.5', { exact: true }).first()).toBeVisible({ timeout: 10000 });
      await expect(buyerPage.getByText('Verified Buyer')).toHaveCount(1);

      assertNoErrors(buyerErrors, 'buyerB verified review PDP');
    } finally {
      await buyerContext.close();
    }

    // 2. Original reviewerA deletes only their own review via UI and confirms aggregate updates to 5.0
    const reviewerContext = await browser.newContext();
    const reviewerPage = await reviewerContext.newPage();
    const reviewerErrors = trackErrors(reviewerPage);

    try {
      await loginThroughUi(reviewerPage, reviewerA.email, reviewerA.password);
      await reviewerPage.goto(`${BASE_URL}/products/${testProduct.id}`);

      await expect(reviewerPage.getByText('Customer Appreciations (2)')).toBeVisible({ timeout: 10000 });
      await expect(reviewerPage.getByTitle('Delete review')).toHaveCount(1);

      reviewerPage.once('dialog', (dialog) => dialog.accept());
      await reviewerPage.getByTitle('Delete review').first().click();

      await expect(
        reviewerPage.getByRole('status').filter({ hasText: 'Review deleted successfully' })
      ).toBeVisible({ timeout: 6000 });

      await expect(reviewerPage.getByText('Customer Appreciations (1)')).toBeVisible({ timeout: 8000 });
      await expect(reviewerPage.getByText('Aarav Mehta', { exact: true })).toHaveCount(0);
      await expect(reviewerPage.getByText('5.0', { exact: true }).first()).toBeVisible();
      await expect(reviewerPage.getByText('1 rating', { exact: true })).toBeVisible();

      assertNoErrors(reviewerErrors, 'reviewerA delete review PDP');
    } finally {
      await reviewerContext.close();
    }
  });
});
