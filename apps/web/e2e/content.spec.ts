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

    await page.route("**/api/v1/worlds/*/levels", async (route) => {
      const url = route.request().url();
      const worldSlug = url.includes("/worlds/daa/") ? "daa" : "dsa";
      const levels = Object.values(bySlug)
        .filter((a) => a.identity.world === worldSlug)
        .map((a) => ({
          slug: a.identity.slug,
          title: a.identity.title,
          algorithmSlug: a.identity.slug,
          category: a.identity.category,
          difficulty: a.identity.difficulty,
          sortOrder: a.identity.order,
          prerequisites: a.identity.prerequisites,
        }));
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({ success: true, data: levels }),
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
    await expect(page.getByText("Data Structures & Algorithms")).toBeVisible();
    await expect(page.getByText("Design & Analysis of Algorithms")).toBeVisible();
    await expect(page.getByRole("link", { name: /Binary Search/i })).toBeVisible();
  });

  for (const [slug, title] of [
    ["binary-search", "Binary Search"],
    ["bfs", "Breadth-First Search"],
    ["merge-sort", "Merge Sort"],
  ]) {
    test(`opens /algorithms/${slug} and switches code tabs`, async ({ page }) => {
      await page.goto(`/algorithms/${slug}`);
      await expect(page.getByRole("heading", { name: title })).toBeVisible();
      await expect(page.getByRole("heading", { name: "Complexity Analysis" })).toBeVisible();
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
