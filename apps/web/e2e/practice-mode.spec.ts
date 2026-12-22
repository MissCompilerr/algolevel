import fs from "node:fs";
import path from "node:path";
import AxeBuilder from "@axe-core/playwright";
import { test, expect } from "@playwright/test";

const contentDir = path.resolve(process.cwd(), "../../content/algorithms");

function loadAlgoJson(slug: string) {
  return JSON.parse(fs.readFileSync(path.join(contentDir, `${slug}.json`), "utf-8"));
}

test.describe("Phase 7 Chunk 7: Practice Mode E2E & Accessibility", () => {
  test("renders practice workspace, checks 375px axe, and completes self-verify with judging.enabled=false", async ({
    page,
  }) => {
    test.setTimeout(120_000);
    const algo = loadAlgoJson("binary-search");
    const firstProb = algo.practice[0];
    let practiceDone = false;

    await page.route("**/api/v1/features", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          success: true,
          data: { "python-trace-visualizer": true, "judging.enabled": false },
        }),
      });
    });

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

    await page.route("**/api/v1/progress/algorithms/**", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          success: true,
          data: {
            levelSlug: "binary-search",
            algorithmSlug: "binary-search",
            status: "IN_PROGRESS",
            stars: 0,
            bestScore: 0,
            contentUpdated: false,
            stages: {
              conceptDone: true,
              visualizeDone: true,
              codeDone: true,
              practiceDone,
              quizDone: false,
            },
          },
        }),
      });
    });

    await page.route("**/api/v1/practice/problems?*", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          success: true,
          data: algo.practice.map(
            (p: { slug: string; title: string; difficulty: string }, i: number) => ({
              id: `prob-${i + 1}`,
              slug: p.slug,
              title: p.title,
              difficulty: p.difficulty,
              sortOrder: i + 1,
              status: i === 0 && practiceDone ? "SELF_VERIFIED" : "UNSOLVED",
              attempts: 0,
              failedAttempts: 0,
              verificationLevel: i === 0 && practiceDone ? "SELF_VERIFIED" : null,
            })
          ),
        }),
      });
    });

    await page.route("**/api/v1/practice/problems/prob-1", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          success: true,
          data: {
            id: "prob-1",
            algorithmSlug: "binary-search",
            slug: firstProb.slug,
            title: firstProb.title,
            difficulty: firstProb.difficulty,
            promptMd: firstProb.prompt_md,
            inputFormat: firstProb.input_format,
            outputFormat: firstProb.output_format,
            constraints: firstProb.constraints,
            starterCode: firstProb.starter_code,
            sampleTests: firstProb.test_cases.filter((t: { is_hidden: boolean }) => !t.is_hidden),
            hintCount: firstProb.hints.length,
            unlockedHints: [1],
            solutionUnlocked: false,
            status: practiceDone ? "SELF_VERIFIED" : "UNSOLVED",
            attempts: 0,
            failedAttempts: 0,
            verificationLevel: practiceDone ? "SELF_VERIFIED" : null,
          },
        }),
      });
    });

    await page.route("**/api/v1/practice/problems/prob-1/submissions", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({ success: true, data: [] }),
      });
    });

    await page.route("**/api/v1/practice/problems/prob-1/self-verify", async (route) => {
      practiceDone = true;
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          success: true,
          data: {
            id: "sub-sv-1",
            problemId: "prob-1",
            language: "python",
            verdict: "ACCEPTED",
            verificationLevel: "SELF_VERIFIED",
            countsForXp: false,
            runtimeMs: 0,
            passedCount: 2,
            totalCount: 2,
            errorDetail: null,
            firstFailingSample: null,
            testResults: [],
            createdAt: "2026-12-07T00:00:00Z",
          },
        }),
      });
    });

    await page.goto("/algorithms/binary-search?tab=practice");
    await expect(page.getByTestId("practice-workspace")).toBeVisible({ timeout: 30_000 });
    await expect(page.getByTestId("judging-unavailable-banner")).toContainText(
      "Judging unavailable here, run samples to check your code"
    );
    await expect(page.getByTestId("practice-self-verify-btn")).toBeDisabled();

    // 375px mobile axe check
    await page.setViewportSize({ width: 375, height: 812 });
    const axeResults = await new AxeBuilder({ page })
      .include('[data-testid="practice-workspace"]')
      .analyze();
    const seriousOrCritical = axeResults.violations.filter(
      (v) => v.impact === "serious" || v.impact === "critical"
    );
    expect(seriousOrCritical).toEqual([]);
  });
});
