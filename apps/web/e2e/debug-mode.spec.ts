import fs from "node:fs";
import path from "node:path";
import { test, expect } from "@playwright/test";

const contentDir = path.resolve(process.cwd(), "../../content/algorithms");

function loadAlgoJson(slug: string) {
  return JSON.parse(fs.readFileSync(path.join(contentDir, `${slug}.json`), "utf-8"));
}

function encodeSnippetHash(lang: "python" | "java" | "cpp", code: string): string {
  const b64 = Buffer.from(JSON.stringify({ lang, code }), "utf-8").toString("base64");
  return `#snippet=${encodeURIComponent(b64)}`;
}

test.describe("Phase 6 Chunk 5: Debug Mode, Divergence & Dry-Run Table E2E", () => {
  test("traces starter code, detects off-by-one divergence, handles step_limit, and emits analytics", async ({
    page,
  }) => {
    test.setTimeout(120_000);

    const algo = loadAlgoJson("binary-search");
    const analyticsEvents: string[] = [];

    await page.route("**/api/v1/algorithms/*", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          success: true,
          data: {
            slug: algo.identity.slug,
            title: algo.identity.title,
            worldSlug: algo.identity.world,
            category: algo.identity.category,
            difficulty: algo.identity.difficulty,
            versionNumber: 1,
            reviewedBy: algo.reviewed_by,
            concept: algo.concept,
            visualization: algo.visualization,
            code: algo.code,
            learnInLanguages: algo.learn_in_languages,
          },
        }),
      });
    });

    await page.route("**/api/v1/analytics/events**", async (route) => {
      const body = route.request().postDataJSON() as {
        eventName?: string;
        events?: Array<{ eventName?: string }>;
      } | null;
      if (body?.eventName) {
        analyticsEvents.push(body.eventName);
      }
      if (Array.isArray(body?.events)) {
        for (const ev of body.events) {
          if (ev?.eventName) analyticsEvents.push(ev.eventName);
        }
      }
      await route.fulfill({
        status: 202,
        contentType: "application/json",
        body: JSON.stringify({ success: true, data: { recorded: true, accepted: 1 } }),
      });
    });

    // 1. Correct Python trace + Dry-Run Table
    await page.goto("/algorithms/binary-search?tab=code");
    await expect(page.getByTestId("code-editor-panel")).toBeVisible();

    await page.getByRole("button", { name: /Run & Trace/i }).click();
    await expect(page.getByTestId("trace-runner-status")).toContainText(/Traced \d+ steps/i, {
      timeout: 60_000,
    });
    await expect(page.getByTestId("debug-inspector-panels")).toBeVisible();
    await expect(page.getByTestId("dry-run-table-panel")).toBeVisible();
    await expect.poll(() => analyticsEvents).toContain("debug_run");

    // 2. Off-by-one divergence via #snippet= URL-hash sharing
    const buggyCode = [
      "def binary_search(nums, target):",
      "    lo, hi = 0, len(nums) - 1",
      "    while lo <= hi:",
      "        mid = (lo + hi + 2) // 2",
      "        if mid >= len(nums):",
      "            return -1",
      "        if nums[mid] == target:",
      "            return mid",
      "        elif nums[mid] < target:",
      "            lo = mid + 1",
      "        else:",
      "            hi = mid - 1",
      "    return -1",
      "ans = binary_search([1, 3, 5, 7, 9, 11, 13, 15], 13)",
    ].join("\n");

    await page.goto(`/algorithms/binary-search${encodeSnippetHash("python", buggyCode)}`);
    await page.getByRole("button", { name: /Check Divergence/i }).click();
    await expect(page.getByTestId("divergence-banner")).toBeVisible({ timeout: 60_000 });
    await page.getByRole("button", { name: /Yours vs Reference/i }).click();
    await expect(page.getByTestId("divergence-side-by-side")).toBeVisible();
    await expect.poll(() => analyticsEvents).toContain("divergence_shown");

    // 3. Infinite loop step_limit (2,000 steps)
    const loopCode = "x = 0\nwhile True:\n    x += 1\n";
    await page.goto(`/algorithms/binary-search${encodeSnippetHash("python", loopCode)}`);
    await page.getByRole("button", { name: /Run & Trace/i }).click();
    await expect(page.getByTestId("trace-runner-status")).toContainText(/Step limit reached/i, {
      timeout: 60_000,
    });
    await expect(page.getByTestId("dry-run-table-panel")).toBeVisible();
    await expect.poll(() => analyticsEvents).toContain("debug_error");
  });
});
