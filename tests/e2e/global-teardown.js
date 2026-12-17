const fs = require('fs');
const os = require('os');
const path = require('path');

const SEED_STATE_FILE = path.join(os.tmpdir(), 'sareekart-playwright-seed.json');

async function loginAdmin(baseUrl) {
  const email = process.env.E2E_ADMIN_EMAIL || 'admin@sareekart.com';
  const password = process.env.E2E_ADMIN_PASSWORD || 'admin123';
  const res = await fetch(`${baseUrl}/api/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password }),
  });
  if (!res.ok) return null;
  const body = await res.json().catch(() => null);
  return body?.data?.token || null;
}

module.exports = async function globalTeardown() {
  if (!fs.existsSync(SEED_STATE_FILE)) return;

  let seedState = null;
  try {
    seedState = JSON.parse(fs.readFileSync(SEED_STATE_FILE, 'utf8'));
  } catch {
    fs.rmSync(SEED_STATE_FILE, { force: true });
    return;
  }

  const baseUrl = (seedState?.baseUrl || 'http://localhost:5173').replace(/\/$/, '');
  const productId = seedState?.productId;
  const imageUrls = Array.isArray(seedState?.imageUrls) ? seedState.imageUrls : [];

  try {
    if (productId) {
      const token = await loginAdmin(baseUrl);
      if (token) {
        await fetch(`${baseUrl}/api/admin/products/${productId}`, {
          method: 'DELETE',
          headers: { Authorization: `Bearer ${token}` },
        }).catch(() => {});

        for (const imageUrl of imageUrls) {
          await fetch(
            `${baseUrl}/api/products/${productId}/images?url=${encodeURIComponent(imageUrl)}`,
            {
              method: 'DELETE',
              headers: { Authorization: `Bearer ${token}` },
            },
          ).catch(() => {});
        }
      }
    }
  } finally {
    fs.rmSync(SEED_STATE_FILE, { force: true });
  }
};
