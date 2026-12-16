const { test, expect } = require('@playwright/test');

async function loginAsCustomer(page) {
  await page.goto('http://localhost:5173/login');
  await page.getByPlaceholder('email@example.com').fill('customer@sareekart.com');
  await page.getByPlaceholder('••••••••').fill('customer123');
  await page.getByRole('button', { name: /sign in/i }).click();
  await page.waitForURL(url => !url.pathname.endsWith('/login'), { timeout: 15000 });
}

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

test.describe('SareeKart Checkout & Coupon UX', () => {
  test('Homepage loads and shows SareeKart branding', async ({ page }) => {
    const errors = trackErrors(page);
    await page.goto('http://localhost:5173/');
    await expect(page.locator('text=SareeKart').first()).toBeVisible();
    expect(errors.consoleErrors).toEqual([]);
    expect(errors.pageErrors).toEqual([]);
    expect(errors.networkErrors).toEqual([]);
  });

  test('Authenticated customer can browse products and view product detail without wishlist errors', async ({ page }) => {
    const errors = trackErrors(page);
    await loginAsCustomer(page);
    await page.goto('http://localhost:5173/products');
    await expect(page).toHaveURL(/\/products/);

    const firstCard = page.locator('a[href*="/products/"]').first();
    await expect(firstCard).toBeVisible({ timeout: 10000 });
    await firstCard.click();

    await expect(page).toHaveURL(/\/products\/\d+/);
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible({ timeout: 8000 });
    await expect(page.getByRole('button', { name: /add to shopping bag/i })).toBeVisible();

    expect(errors.consoleErrors).toEqual([]);
    expect(errors.pageErrors).toEqual([]);
    expect(errors.networkErrors).toEqual([]);
  });

  test('Authenticated checkout renders stepper, addresses, order summary, and coupon validation', async ({ page }) => {
    const errors = trackErrors(page);
    await loginAsCustomer(page);

    // Navigate to catalog and open an in-stock product detail page
    await page.goto('http://localhost:5173/products');
    const productLinks = page.locator('a[href*="/products/"]');
    await expect(productLinks.first()).toBeVisible({ timeout: 10000 });
    await productLinks.first().click();
    await expect(page).toHaveURL(/\/products\/\d+/);

    // Add item to bag via PDP -> AddedToCartModal -> CartDrawer -> CheckoutPage
    const addBtn = page.getByRole('button', { name: /add to shopping bag/i });
    await expect(addBtn).toBeEnabled({ timeout: 8000 });
    await addBtn.click();

    await expect(page.getByText('Added to Your Collection')).toBeVisible({ timeout: 5000 });
    await page.getByRole('button', { name: /view cart/i }).click();

    const proceedBtn = page.getByRole('button', { name: /proceed to checkout/i });
    await expect(proceedBtn).toBeVisible({ timeout: 5000 });
    await proceedBtn.click();

    await expect(page).toHaveURL(/\/checkout/);
    await expect(page.getByRole('heading', { name: /secure checkout/i })).toBeVisible({ timeout: 10000 });

    // Wait for cart sync to finish and Delivery Information step to render
    await expect(page.getByRole('heading', { name: /delivery information/i })).toBeVisible({ timeout: 10000 });

    // Stepper verification
    const main = page.getByRole('main');
    await expect(main.getByText('Address', { exact: true }).first()).toBeVisible();
    await expect(main.getByText('Payment', { exact: true }).first()).toBeVisible();
    await expect(main.getByText('Placed', { exact: true }).first()).toBeVisible();

    // Order summary verification
    await expect(main.getByRole('heading', { name: /order summary/i })).toBeVisible();
    await expect(main.getByText('Subtotal', { exact: true })).toBeVisible();
    await expect(main.getByText('GST (Tax 5%)')).toBeVisible();
    await expect(main.getByText('Shipping Fee')).toBeVisible();
    await expect(main.getByText('Grand Total')).toBeVisible();

    // Coupon client-side and server-side validation error handling
    const couponInput = page.getByPlaceholder(/WELCOME10/i);
    await expect(couponInput).toBeVisible();
    await couponInput.fill('bad code!');
    await page.getByRole('button', { name: /^apply$/i }).click();
    await expect(page.getByText(/A-Z, 0-9, hyphen, underscore only/i)).toBeVisible({ timeout: 5000 });

    await couponInput.fill('NOTAREALCODE99');
    await page.getByRole('button', { name: /^apply$/i }).click();
    await expect(page.getByText(/invalid|not found|expired|does not exist/i).first()).toBeVisible({ timeout: 5000 });

    // Saved addresses vs new address form verification, then advance to Payment step
    const savedToggle = page.getByRole('button', { name: /^Saved \(\d+\)$/i });
    if (await savedToggle.isVisible({ timeout: 3000 }).catch(() => false)) {
      await expect(page.getByRole('button', { name: /deliver here & proceed/i })).toBeVisible();
      await page.getByRole('button', { name: /add a different address/i }).click();
      await expect(page.getByText(/save this address to my address book/i)).toBeVisible();
      await page.getByRole('button', { name: /back to saved addresses/i }).click();
      await page.getByRole('button', { name: /deliver here & proceed/i }).click();
    } else {
      await page.getByPlaceholder("Recipient's full name").fill('Asha Devi');
      await page.getByPlaceholder('10-digit mobile number').fill('9876543210');
      await page.getByPlaceholder(/Flat\/House number/i).fill('12 Silk Bazaar Road');
      await page.getByPlaceholder('City name').fill('Hyderabad');
      await page.getByPlaceholder('State name').fill('Telangana');
      await page.getByPlaceholder('6-digit PIN').fill('500001');
      await page.getByRole('button', { name: /proceed to payment/i }).click();
    }

    await expect(page.getByRole('heading', { name: /select payment method/i })).toBeVisible({ timeout: 8000 });
    await expect(page.getByText('Cash on Delivery')).toBeVisible();

    expect(errors.consoleErrors).toEqual([]);
    expect(errors.pageErrors).toEqual([]);
    expect(errors.networkErrors).toEqual([]);
  });
});
