import fs from "node:fs";
import path from "node:path";
import { test, expect } from "@playwright/test";
import AxeBuilder from "@axe-core/playwright";

const contentDir = path.resolve(process.cwd(), "../../content/algorithms");

function loadAlgoJson(slug: string) {
  return JSON.parse(fs.readFileSync(path.join(contentDir, `${slug}.json`), "utf-8"));
}

test.describe("Phase 5 Guest Progression, Roadmap & Graded Quiz E2E", () => {
  test("guest completes Binary Search roadmap + quiz, earns stars, and unlocks Merge Sort", async ({
    page,
  }) => {
    const bs = loadAlgoJson("binary-search");
    let conceptDone = false;
    let visualizeDone = false;
    let quizDone = false;
    let stars = 0;

    await page.route("**/api/v1/progress/map*", async (route) => {
      const isDaa = route.request().url().includes("world=daa");
      const levels = isDaa
        ? [
            {
              levelSlug: "merge-sort",
              title: "Merge Sort",
              algorithmSlug: "merge-sort",
              category: "Divide and Conquer",
              difficulty: "intermediate",
              sortOrder: 1,
              prerequisites: ["binary-search"],
              status: stars >= 1 ? "UNLOCKED" : "LOCKED",
              stars: 0,
              bestScore: 0,
              nextStep: "concept",
              comingSoon: false,
              contentUpdated: false,
            },
          ]
        : [
            {
              levelSlug: "binary-search",
              title: "Binary Search",
              algorithmSlug: "binary-search",
              category: "Searching",
              difficulty: "beginner",
              sortOrder: 1,
              prerequisites: [],
              status: stars >= 1 ? "COMPLETED" : "UNLOCKED",
              stars,
              bestScore: stars >= 1 ? 100 : 0,
              nextStep: quizDone ? "completed" : "concept",
              comingSoon: false,
              contentUpdated: false,
            },
          ];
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
            hasProgress: true,
            algorithmSlug: "binary-search",
            title: "Binary Search",
            worldSlug: "dsa",
            nextStage: "concept",
            stars,
            status: stars >= 1 ? "COMPLETED" : "UNLOCKED",
          },
        }),
      });
    });

    await page.route("**/api/v1/algorithms/binary-search", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          success: true,
          data: {
            slug: bs.identity.slug,
            title: bs.identity.title,
            worldSlug: bs.identity.world,
            category: bs.identity.category,
            difficulty: bs.identity.difficulty,
            versionNumber: 1,
            reviewedBy: bs.reviewed_by,
            concept: bs.concept,
            visualization: bs.visualization,
            code: bs.code,
            learnInLanguages: bs.learn_in_languages,
          },
        }),
      });
    });

    await page.route("**/api/v1/progress/algorithms/binary-search/stages/*", async (route) => {
      const stage = route.request().url().split("/").pop();
      if (stage === "concept") conceptDone = true;
      if (stage === "visualize") visualizeDone = true;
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
            status: "IN_PROGRESS",
            stars,
            bestScore: 0,
            stages: {
              conceptDone,
              visualizeDone,
              codeDone: false,
              practiceDone: false,
              quizDone,
            },
            nextStage: visualizeDone ? "code" : "visualize",
          },
        }),
      });
    });

    await page.route("**/api/v1/progress/algorithms/binary-search", async (route) => {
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
            status: stars >= 1 ? "COMPLETED" : "UNLOCKED",
            stars,
            bestScore: stars >= 1 ? 100 : 0,
            stages: {
              conceptDone,
              visualizeDone,
              codeDone: false,
              practiceDone: false,
              quizDone,
            },
            nextStage: "concept",
          },
        }),
      });
    });

    await page.route("**/api/v1/quizzes/binary-search/attempts", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          success: true,
          data: {
            attemptId: "e2e-att-1",
            algorithmSlug: "binary-search",
            expiresAt: new Date(Date.now() + 20 * 60_000).toISOString(),
            totalQuestions: 2,
            questions: [
              {
                questionId: "q1",
                prompt: bs.quiz[0].prompt,
                difficulty: "easy",
                options: bs.quiz[0].options,
              },
              {
                questionId: "q2",
                prompt: bs.quiz[1].prompt,
                difficulty: "easy",
                options: bs.quiz[1].options,
              },
            ],
          },
        }),
      });
    });

    await page.route("**/api/v1/quizzes/attempts/e2e-att-1/submit", async (route) => {
      quizDone = true;
      stars = 2;
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          success: true,
          data: {
            attemptId: "e2e-att-1",
            algorithmSlug: "binary-search",
            score: 100,
            correctCount: 2,
            totalQuestions: 2,
            starsEarned: 2,
            totalStars: 2,
            passed: true,
            alreadySubmitted: false,
            unlockedLevels: ["merge-sort"],
            review: [
              {
                questionId: "q1",
                prompt: bs.quiz[0].prompt,
                selectedOptionKey: "b",
                correctOptionKey: "b",
                isCorrect: true,
                explanation: bs.quiz[0].explanation,
              },
              {
                questionId: "q2",
                prompt: bs.quiz[1].prompt,
                selectedOptionKey: "b",
                correctOptionKey: "b",
                isCorrect: true,
                explanation: bs.quiz[1].explanation,
              },
            ],
          },
        }),
      });
    });

    // 1. Open map and click Binary Search -> Start
    await page.goto("/map");
    await page
      .getByRole("button", { name: "Binary Search, level 1, 0 stars, unlocked" })
      .click({ force: true });
    await page.getByRole("link", { name: "Start" }).click();

    // 2. Complete Visualize to unlock Quiz
    const roadmap = page.getByRole("region", { name: "Algorithm Learning Roadmap" });
    await expect(roadmap.getByRole("button", { name: "Finish Visualize" })).toBeDisabled();
    await roadmap.getByRole("button", { name: "Mark Done" }).nth(1).click();

    await expect(roadmap.getByRole("button", { name: "Start Quiz" })).toBeEnabled();
    await roadmap.getByRole("button", { name: "Start Quiz" }).click();

    // 3. Complete Quiz
    await page.getByRole("button", { name: "Begin Quiz Attempt" }).click();
    await page.getByRole("radio").first().click();
    await page.getByRole("button", { name: "Next Question" }).click();
    await page.getByRole("radio").first().click();
    await page.getByRole("button", { name: "Finish & Submit" }).click();
    await page.getByRole("button", { name: "Confirm Submit" }).click();

    await expect(page.getByText(/Quiz Results: 100% \(2\/2\)/i)).toBeVisible();
    await expect(page.getByText(/Unlocked: merge-sort!/i)).toBeVisible();

    // 4. Return to map and verify guest sign-up prompt & DAA unlock
    await page
      .getByRole("region", { name: "Quiz Results" })
      .getByRole("link", { name: "Back to Map" })
      .click();
    await expect(page.getByText(/Sign up to keep your stars/i)).toBeVisible();
    await page.getByRole("tab", { name: "DAA World" }).click();
    await expect(
      page.getByRole("button", { name: "Merge Sort, level 1, 0 stars, unlocked" })
    ).toBeVisible();

    // 5. Guest signs up and keeps merged progress on /map
    await page.route("**/api/v1/auth/register", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          success: true,
          data: { message: "Check your email to verify your account." },
        }),
      });
    });

    await page.getByRole("tab", { name: "DSA World" }).click();
    await page.getByRole("link", { name: "Save Progress" }).click();
    await expect(page).toHaveURL(/\/signup/);
    await page.goto("/map");
    await expect(
      page.getByRole("button", { name: "Binary Search, level 1, 2 stars, completed" })
    ).toBeVisible();
  });

  test("map passes axe accessibility audit and works at 375px mobile width", async ({ page }) => {
    await page.setViewportSize({ width: 375, height: 812 });
    await page.route("**/api/v1/progress/map*", async (route) => {
      await route.fulfill({
        status: 200,
        contentType: "application/json",
        body: JSON.stringify({
          success: true,
          data: [
            {
              levelSlug: "binary-search",
              title: "Binary Search",
              algorithmSlug: "binary-search",
              category: "Searching",
              difficulty: "beginner",
              sortOrder: 1,
              prerequisites: [],
              status: "UNLOCKED",
              stars: 0,
              bestScore: 0,
              nextStep: "concept",
              comingSoon: false,
              contentUpdated: false,
            },
          ],
        }),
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

    await page.goto("/map");
    await page.getByRole("button", { name: "Switch to list view" }).click();
    await expect(page.getByRole("list", { name: "DSA level list" })).toBeVisible();

    const axeResults = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa"]).analyze();
    const seriousOrCritical = axeResults.violations.filter(
      (v) => v.impact === "critical" || v.impact === "serious"
    );
    expect(seriousOrCritical).toEqual([]);
  });
});
