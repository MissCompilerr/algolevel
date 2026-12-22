import fs from "node:fs";
import path from "node:path";
import { test, expect } from "@playwright/test";

const contentDir = path.resolve(process.cwd(), "../../content/algorithms");

function loadAlgoJson(slug: string) {
  return JSON.parse(fs.readFileSync(path.join(contentDir, `${slug}.json`), "utf-8"));
}

test.describe("Content Map & Algorithm Pages", () => {
  test.beforeEach(async ({ page }) => {
    const bs = loadAlgoJson("binary-search");
    const bfs = loadAlgoJson("bfs");
    const ms = loadAlgoJson("merge-sort");
    const bySlug: Record<string, ReturnType<typeof loadAlgoJson>> = {
      "binary-search": bs,
      bfs,
      "merge-sort": ms,
    };

    await page.route("**/api/v1/worlds", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          success: true,
          data: [
            {
              slug: "dsa",
              title: "Data Structures & Algorithms",
              description: "DSA",
              sortOrder: 1,
            },
            {
              slug: "daa",
              title: "Design & Analysis of Algorithms",
              description: "DAA",
              sortOrder: 2,
            },
          ],
        }),
      });
    });

    await page.route("**/api/v1/progress/map*", async (route) => {
      const url = route.request().url();
      const worldSlug = url.includes("world=daa") ? "daa" : "dsa";
      const levels = Object.values(bySlug)
        .filter((a) => a.identity.world === worldSlug)
        .map((a) => ({
          levelSlug: a.identity.slug,
          title: a.identity.title,
          algorithmSlug: a.identity.slug,
          category: a.identity.category,
          difficulty: a.identity.difficulty,
          sortOrder: a.identity.order,
          prerequisites: a.identity.prerequisites,
          status: "UNLOCKED",
          stars: 0,
          bestScore: 0,
          nextStep: "concept",
          comingSoon: false,
          contentUpdated: false,
        }));
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({ success: true, data: levels }),
      });
    });

    await page.route("**/api/v1/progress/continue", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          success: true,
          data: {
            hasProgress: false,
            algorithmSlug: "binary-search",
            title: "Binary Search",
            worldSlug: "dsa",
            nextStage: "concept",
            stars: 0,
            status: "UNLOCKED",
          },
        }),
      });
    });

    await page.route("**/api/v1/progress/algorithms/*", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          success: true,
          data: {
            algorithmSlug: "binary-search",
            title: "Binary Search",
            worldSlug: "dsa",
            contentUpdated: false,
            status: "UNLOCKED",
            stars: 0,
            bestScore: 0,
            stages: {
              conceptDone: false,
              visualizeDone: false,
              codeDone: false,
              practiceDone: false,
              quizDone: false,
            },
            nextStage: "concept",
          },
        }),
      });
    });

    await page.route("**/api/v1/algorithms/*", async (route) => {
      const slug = route.request().url().split("/").pop() ?? "";
      const algo = bySlug[slug];
      if (!algo) {
        await route.fulfill({
          status: 404,
          contentType: "application/problem+json",
          body: JSON.stringify({ title: "Not Found", status: 404 }),
        });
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

  test("renders /map with DSA and DAA worlds", async ({ page }) => {
    await page.goto("/map");
    await expect(page.getByRole("heading", { name: "Algorithm Map" })).toBeVisible();
    await expect(page.getByRole("tab", { name: "DSA World" })).toBeVisible();
    await expect(page.getByRole("tab", { name: "DAA World" })).toBeVisible();
    await expect(
      page.getByRole("button", { name: /Binary Search, level 1, 0 stars, unlocked/i })
    ).toBeVisible();
  });

  for (const [slug, title] of [
    ["binary-search", "Binary Search"],
    ["bfs", "Breadth-First Search"],
    ["merge-sort", "Merge Sort"],
  ]) {
    test(`opens /algorithms/${slug} and switches code tabs`, async ({ page }) => {
      await page.goto(`/algorithms/${slug}`);
      await expect(page.getByRole("heading", { name: title })).toBeVisible();
      await page.getByTestId("workspace-tab-concept").click();
      await expect(page.getByRole("heading", { name: "Complexity Analysis" })).toBeVisible();
      await page.getByTestId("workspace-tab-visualize").click();
      const javaTab = page
        .getByRole("region", { name: `${title} Interactive Visualizer` })
        .getByRole("tab", { name: "Java" });
      await javaTab.click();
      await expect(javaTab).toHaveAttribute("aria-selected", "true");
    });
  }

  test("shows 404 state for unknown slug", async ({ page }) => {
    await page.goto("/algorithms/does-not-exist");
    await expect(page.getByRole("heading", { name: /404 — Algorithm Not Found/i })).toBeVisible();
  });
});
