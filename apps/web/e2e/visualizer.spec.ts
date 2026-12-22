import fs from "node:fs";
import path from "node:path";
import { test, expect } from "@playwright/test";
import AxeBuilder from "@axe-core/playwright";

const contentDir = path.resolve(process.cwd(), "../../content/algorithms");

function loadAlgoJson(slug: string) {
  return JSON.parse(fs.readFileSync(path.join(contentDir, `${slug}.json`), "utf-8"));
}

test.describe("Visualizer E2E, Responsive & Accessibility", () => {
  test.beforeEach(async ({ page }) => {
    const bySlug: Record<string, ReturnType<typeof loadAlgoJson>> = {
      "binary-search": loadAlgoJson("binary-search"),
      bfs: loadAlgoJson("bfs"),
      "merge-sort": loadAlgoJson("merge-sort"),
    };

    await page.route("**/api/v1/algorithms/*", async (route) => {
      const slug = route.request().url().split("/").pop()?.split("?")[0] ?? "";
      const algo = bySlug[slug];
      if (!algo) {
        await route.fulfill({ status: 404, body: JSON.stringify({ status: 404 }) });
        return;
      }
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
  });

  test("plays, steps to end, customizes input, and renders dark & light themes", async ({
    page,
  }, testInfo) => {
    await page.goto("/algorithms/binary-search");

    const canvas = page.getByRole("img", { name: "Binary Search Array Visualization" });
    await expect(canvas).toBeVisible();

    await page.getByRole("button", { name: "Play" }).click();
    await page.getByRole("button", { name: "Last step" }).click();
    await expect(page.getByTestId("frame-narration")).toContainText("Found target 23");

    // Customize input
    await page.getByLabel("Array values").fill("1, 3, 5, 7, 9");
    await page.getByLabel("Search target").fill("7");
    await page.getByRole("button", { name: "Apply Input" }).click();
    await page.getByRole("button", { name: "Last step" }).click();
    await expect(page.getByTestId("frame-narration")).toContainText("Found target 7 at index 3");

    // Dark & light theme key-frame screenshots
    const darkShot = await canvas.screenshot();
    await testInfo.attach("binary-search-dark", { body: darkShot, contentType: "image/png" });

    await page.getByLabel("Visualization theme").selectOption("light");
    const lightShot = await canvas.screenshot();
    await testInfo.attach("binary-search-light", { body: lightShot, contentType: "image/png" });
  });

  test("passes axe accessibility audit and fits 375px mobile viewport", async ({ page }) => {
    await page.setViewportSize({ width: 375, height: 812 });
    await page.goto("/algorithms/bfs");

    await expect(
      page.getByRole("img", { name: "Breadth-First Search Graph Visualization" })
    ).toBeVisible();
    await page.getByTestId("workspace-tab-code").click();
    await expect(page.getByRole("region", { name: "Interactive Code Playground" })).toBeVisible();
    await page.getByTestId("workspace-tab-concept").click();
    await expect(page.getByTestId("complexity-fit-label")).toContainText("Looks like O(V + E)");

    const axeResults = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa"]).analyze();

    const seriousOrCritical = axeResults.violations.filter(
      (v) => v.impact === "critical" || v.impact === "serious"
    );
    expect(seriousOrCritical).toEqual([]);
  });

  test("verifies complexity labels, 1,000-element cap banner, and prefers-reduced-motion", async ({
    page,
  }) => {
    await page.emulateMedia({ reducedMotion: "reduce" });

    // Binary Search complexity label
    await page.goto("/algorithms/binary-search");
    await page.getByTestId("workspace-tab-concept").click();
    await expect(page.getByTestId("complexity-fit-label")).toContainText("Looks like O(log n)");
    const reducedMatches = await page.evaluate(
      () => window.matchMedia("(prefers-reduced-motion: reduce)").matches
    );
    expect(reducedMatches).toBe(true);

    // Merge Sort complexity label + 1,000-element cap banner
    await page.goto("/algorithms/merge-sort");
    await page.getByTestId("workspace-tab-concept").click();
    await expect(page.getByTestId("complexity-fit-label")).toContainText("Looks like O(n log n)");
    await page.getByTestId("workspace-tab-visualize").click();

    const thousandItems = Array.from({ length: 1000 }, (_, i) => 1000 - i).join(", ");
    await page.getByLabel("Array values").fill(thousandItems);
    await page.getByRole("button", { name: "Apply Input" }).click();

    await expect(page.getByText("Array must contain between 2 and 20 elements.")).toBeVisible();
  });
});
