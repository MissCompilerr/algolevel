import { expect, test } from "@playwright/test";

const MAILPIT_URL = process.env.MAILPIT_URL || "http://localhost:8025";

test.describe("Authentication E2E (requires full stack + Mailpit)", () => {
  test.skip(
    !process.env.E2E_AUTH_STACK,
    "Set E2E_AUTH_STACK=1 when postgres, redis, mailpit, api, and web are running"
  );

  test("signup -> verify via Mailpit -> login -> edit username -> logout", async ({
    page,
    request,
  }) => {
    const unique = Date.now();
    const email = `e2e_${unique}@example.com`;
    const password = "StrongPass99!";
    const nextUsername = `e2e_user_${unique}`;

    // 1. Sign up
    await page.goto("/signup");
    await page.getByLabel(/^email$/i).fill(email);
    await page.getByLabel(/^password$/i).fill(password);
    await page.getByLabel(/confirm password/i).fill(password);
    await page.getByRole("button", { name: /sign up/i }).click();
    await expect(page.getByText(/verification link has been sent/i)).toBeVisible();

    // 2. Read verification link from Mailpit API
    const listRes = await request.get(`${MAILPIT_URL}/api/v1/messages`);
    expect(listRes.ok()).toBeTruthy();
    const listJson = await listRes.json();
    const msg = listJson.messages.find((m: { To: Array<{ Address: string }> }) =>
      m.To.some((t) => t.Address === email)
    );
    expect(msg).toBeTruthy();

    const detailRes = await request.get(`${MAILPIT_URL}/api/v1/message/${msg.ID}`);
    const detailJson = await detailRes.json();
    const tokenMatch = String(detailJson.Text).match(/token=([^\s]+)/);
    expect(tokenMatch).toBeTruthy();

    // 3. Verify email
    await page.goto(`/verify-email?token=${encodeURIComponent(tokenMatch![1])}`);
    await expect(page.getByText(/email verified successfully/i)).toBeVisible();

    // 4. Log in
    await page.goto("/login");
    await page.getByLabel(/email/i).fill(email);
    await page.getByLabel(/password/i).fill(password);
    await page.getByRole("button", { name: /^sign in$/i }).click();
    await page.waitForURL("/");

    // 5. Edit username on /settings
    await page.goto("/settings");
    await page.getByLabel(/username/i).fill(nextUsername);
    await page.getByRole("button", { name: /save changes/i }).click();
    await expect(page.getByText(/profile updated/i)).toBeVisible();

    // 6. Logout
    await page.getByRole("button", { name: /sign out$/i }).click();
    await expect(page.getByRole("link", { name: /sign in/i })).toBeVisible();
  });
});
