import { test, expect } from "@playwright/test";

test.describe("AlgoLevel Web Smoke Tests", () => {
  test("landing page renders title and status link", async ({ page }) => {
    await page.goto("/");
    await expect(page.locator("h1")).toContainText(
      "Master Algorithms with Execution-Backed Visualizations"
    );
    const statusLink = page
      .getByRole("link", { name: /System Status|Check API Connection/i })
      .first();
    await expect(statusLink).toBeVisible();
  });

  test("status page loads and displays Backend API Gateway card", async ({ page }) => {
    await page.goto("/status");
    await expect(page.getByRole("heading", { name: "System Status" })).toBeVisible();
    await expect(page.getByText("Backend API Gateway")).toBeVisible();
  });
});
