const fs = require('fs');
const os = require('os');
const path = require('path');

const SEED_STATE_FILE = path.join(os.tmpdir(), 'sareekart-playwright-seed.json');
const BASELINE_SKU_PREFIX = 'E2E-BASELINE-';

// Valid 1x1 rgba PNG so backend magic-byte ImageValidator accepts the upload
// and browser renders /uploads/... with HTTP 200.
const TINY_PNG_BASE64 =
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==';

async function fetchJson(url, options = {}) {
  const res = await fetch(url, options);
  const text = await res.text();
  let body = null;
  try {
    body = text ? JSON.parse(text) : null;
  } catch {
    body = text;
  }
  return { res, body };
}

async function loginAdmin(baseUrl) {
  const email = process.env.E2E_ADMIN_EMAIL || 'admin@sareekart.com';
  const password = process.env.E2E_ADMIN_PASSWORD || 'admin123';
  const { res, body } = await fetchJson(`${baseUrl}/api/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password }),
  });
  if (!res.ok || !body?.data?.token) {
    throw new Error(`Playwright globalSetup: admin login failed (${res.status}): ${JSON.stringify(body)}`);
  }
  return body.data.token;
}

async function isImageReachable(baseUrl, imageUrl) {
  if (!imageUrl || typeof imageUrl !== 'string') return false;
  if (imageUrl.startsWith('data:')) return true;
  const targetUrl = imageUrl.startsWith('http') ? imageUrl : `${baseUrl}${imageUrl}`;
  const res = await fetch(targetUrl);
  return res.status === 200;
}

async function cleanupPreviousStaleSeed(baseUrl, token) {
  if (!fs.existsSync(SEED_STATE_FILE)) return;
  try {
    const raw = JSON.parse(fs.readFileSync(SEED_STATE_FILE, 'utf8'));
    if (raw?.productId) {
      await fetch(`${baseUrl}/api/admin/products/${raw.productId}`, {
        method: 'DELETE',
        headers: { Authorization: `Bearer ${token}` },
      }).catch(() => {});
      for (const imageUrl of raw.imageUrls || []) {
        await fetch(
          `${baseUrl}/api/products/${raw.productId}/images?url=${encodeURIComponent(imageUrl)}`,
          {
            method: 'DELETE',
            headers: { Authorization: `Bearer ${token}` },
          },
        ).catch(() => {});
      }
    }
  } catch {
    // Ignore corrupt leftover temp state
  } finally {
    fs.rmSync(SEED_STATE_FILE, { force: true });
  }
}

async function resolveCategoryId(baseUrl) {
  const { res, body } = await fetchJson(`${baseUrl}/api/categories`);
  if (res.ok && Array.isArray(body?.data) && body.data.length > 0) {
    return body.data[0].id;
  }
  return 1;
}

module.exports = async function globalSetup(config) {
  const baseUrl = (
    config?.projects?.[0]?.use?.baseURL ||
    process.env.PLAYWRIGHT_BASE_URL ||
    'http://localhost:5173'
  ).replace(/\/$/, '');

  const token = await loginAdmin(baseUrl);
  await cleanupPreviousStaleSeed(baseUrl, token);

  const { res: productsRes, body: productsBody } = await fetchJson(
    `${baseUrl}/api/products?page=0&size=50`,
    {
      headers: { Authorization: `Bearer ${token}` },
    },
  );
  if (!productsRes.ok) {
    throw new Error(
      `Playwright globalSetup: failed to query /api/products (${productsRes.status})`,
    );
  }

  const products = productsBody?.data?.content || [];
  const existingInStock = products.filter(
    (p) => p && p.active && Number(p.totalStock) > 0,
  );
  const existingBaseline = existingInStock.find(
    (p) => typeof p.sku === 'string' && p.sku.startsWith(BASELINE_SKU_PREFIX),
  );

  if (existingBaseline) {
    const primaryImage =
      existingBaseline.images?.find((img) => img.isPrimary)?.url ||
      existingBaseline.images?.[0]?.url;
    if (await isImageReachable(baseUrl, primaryImage)) {
      return;
    }
  }

  const runId = `${Date.now()}-${Math.floor(Math.random() * 1000)}`;
  const sku = `${BASELINE_SKU_PREFIX}${runId}`;
  const variantSku = `${BASELINE_SKU_PREFIX}VAR-${runId}`;
  const categoryId = await resolveCategoryId(baseUrl);

  const basePayload = {
    name: 'E2E Baseline Kanchipuram Silk Saree',
    description:
      'Deterministic baseline handloom silk saree seeded by Playwright globalSetup for storefront E2E checks.',
    shortDescription: 'Pure Kanchipuram silk saree with traditional zari pallu',
    basePrice: 5499,
    categoryId,
    fabric: 'Kanchipuram Silk',
    occasion: 'Festive',
    sku,
    active: true,
    featured: true,
    variants: [
      {
        size: 'Free Size',
        color: 'Crimson Gold',
        stockQuantity: 50,
        priceAdjustment: 0,
        sku: variantSku,
        active: true,
      },
    ],
  };

  const { res: createRes, body: createBody } = await fetchJson(
    `${baseUrl}/api/admin/products`,
    {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify(basePayload),
    },
  );
  if (!createRes.ok || !createBody?.data?.id) {
    throw new Error(
      `Playwright globalSetup: failed to create baseline product (${createRes.status}): ${JSON.stringify(createBody)}`,
    );
  }

  const productId = createBody.data.id;
  const uploadedImageUrls = [];

  try {
    const form = new FormData();
    const pngBuffer = Buffer.from(TINY_PNG_BASE64, 'base64');
    form.append('files', new Blob([pngBuffer], { type: 'image/png' }), 'baseline-saree.png');

    const { res: uploadRes, body: uploadBody } = await fetchJson(
      `${baseUrl}/api/products/${productId}/images`,
      {
        method: 'POST',
        headers: { Authorization: `Bearer ${token}` },
        body: form,
      },
    );
    const urls = uploadBody?.data?.urls || [];
    if (!uploadRes.ok || urls.length === 0) {
      throw new Error(
        `Playwright globalSetup: failed to upload baseline PNG (${uploadRes.status}): ${JSON.stringify(uploadBody)}`,
      );
    }

    const primaryImageUrl = urls[0];
    uploadedImageUrls.push(...urls);

    const { res: updateRes, body: updateBody } = await fetchJson(
      `${baseUrl}/api/admin/products/${productId}`,
      {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          ...basePayload,
          images: [
            {
              url: primaryImageUrl,
              altText: 'E2E Baseline Kanchipuram Silk Saree',
              isPrimary: true,
              sortOrder: 0,
            },
          ],
        }),
      },
    );
    if (!updateRes.ok) {
      throw new Error(
        `Playwright globalSetup: failed to attach baseline PNG (${updateRes.status}): ${JSON.stringify(updateBody)}`,
      );
    }

    if (!(await isImageReachable(baseUrl, primaryImageUrl))) {
      throw new Error(
        `Playwright globalSetup: uploaded baseline image did not return HTTP 200 at ${baseUrl}${primaryImageUrl}`,
      );
    }

    fs.writeFileSync(
      SEED_STATE_FILE,
      JSON.stringify(
        {
          baseUrl,
          productId,
          sku,
          imageUrls: uploadedImageUrls,
          createdAt: new Date().toISOString(),
        },
        null,
        2,
      ),
    );
  } catch (err) {
    await fetch(`${baseUrl}/api/admin/products/${productId}`, {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${token}` },
    }).catch(() => {});
    for (const url of uploadedImageUrls) {
      await fetch(
        `${baseUrl}/api/products/${productId}/images?url=${encodeURIComponent(url)}`,
        {
          method: 'DELETE',
          headers: { Authorization: `Bearer ${token}` },
        },
      ).catch(() => {});
    }
    throw err;
  }
};
