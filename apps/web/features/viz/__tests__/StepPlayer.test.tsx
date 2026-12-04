import React from "react";
import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { render, screen, fireEvent, act } from "@testing-library/react";
import { usePlayer, PlayerControls, MAX_FRAMES, type Frame } from "@algolevel/viz";

function makeFrames(count: number): Frame[] {
  return Array.from({ length: count }, (_, idx) => ({
    index: idx,
    codeLine: idx + 1,
    event: idx === 0 ? "init" : idx === count - 1 ? "done" : "compare",
    state: { step: idx },
    narration: `Narration for step ${idx + 1}`,
    highlights: { indices: [idx] },
    counters: { comparisons: idx, writes: 0, queueOps: 0, recursiveCalls: 0 },
  }));
}

function PlayerHarness({ frames, onComplete }: { frames: Frame[]; onComplete?: () => void }) {
  const player = usePlayer(frames, { onComplete });
  return (
    <div>
      <input type="text" aria-label="Custom text input" />
      <PlayerControls player={player} />
      <div data-testid="reduced-state">{player.reducedMotion ? "reduced" : "animated"}</div>
    </div>
  );
}

describe("Step Player Core", () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.restoreAllMocks();
  });

  it("supports first, prev, next, last, scrubber, and aria-live narration", () => {
    render(<PlayerHarness frames={makeFrames(4)} />);

    expect(screen.getByTestId("step-counter")).toHaveTextContent("Step 1 of 4");
    expect(screen.getByText("Narration for step 1")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Next step" }));
    expect(screen.getByTestId("step-counter")).toHaveTextContent("Step 2 of 4");
    expect(screen.getByText("Narration for step 2")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Last step" }));
    expect(screen.getByTestId("step-counter")).toHaveTextContent("Step 4 of 4");

    fireEvent.click(screen.getByRole("button", { name: "Previous step" }));
    expect(screen.getByTestId("step-counter")).toHaveTextContent("Step 3 of 4");

    fireEvent.click(screen.getByRole("button", { name: "First step" }));
    expect(screen.getByTestId("step-counter")).toHaveTextContent("Step 1 of 4");

    fireEvent.change(screen.getByLabelText("Step scrubber"), { target: { value: "2" } });
    expect(screen.getByTestId("step-counter")).toHaveTextContent("Step 3 of 4");
  });

  it("plays automatically via requestAnimationFrame and stops on completion", () => {
    let now = 0;
    vi.spyOn(performance, "now").mockImplementation(() => now);
    vi.spyOn(window, "requestAnimationFrame").mockImplementation((cb) => {
      return window.setTimeout(() => cb(now), 16);
    });
    vi.spyOn(window, "cancelAnimationFrame").mockImplementation((id) => {
      window.clearTimeout(id);
    });

    const onComplete = vi.fn();
    render(<PlayerHarness frames={makeFrames(3)} onComplete={onComplete} />);

    fireEvent.click(screen.getByRole("button", { name: "Play" }));
    expect(screen.getByRole("button", { name: "Pause" })).toBeInTheDocument();

    act(() => {
      now += 700;
      vi.advanceTimersByTime(700);
    });
    expect(screen.getByTestId("step-counter")).toHaveTextContent("Step 2 of 3");

    act(() => {
      now += 700;
      vi.advanceTimersByTime(700);
    });
    expect(screen.getByTestId("step-counter")).toHaveTextContent("Step 3 of 3");
    expect(onComplete).toHaveBeenCalledTimes(1);
    expect(screen.getByRole("button", { name: "Play" })).toBeInTheDocument();
  });

  it("handles keyboard shortcuts and ignores them when an input is focused", () => {
    render(<PlayerHarness frames={makeFrames(5)} />);

    fireEvent.keyDown(window, { key: "ArrowRight" });
    expect(screen.getByTestId("step-counter")).toHaveTextContent("Step 2 of 5");

    fireEvent.keyDown(window, { key: "End" });
    expect(screen.getByTestId("step-counter")).toHaveTextContent("Step 5 of 5");

    fireEvent.keyDown(window, { key: "Home" });
    expect(screen.getByTestId("step-counter")).toHaveTextContent("Step 1 of 5");

    const textInput = screen.getByLabelText("Custom text input");
    textInput.focus();
    fireEvent.keyDown(textInput, { key: "ArrowRight" });
    expect(screen.getByTestId("step-counter")).toHaveTextContent("Step 1 of 5");
  });

  it("enforces MAX_FRAMES cap and shows truncation banner", () => {
    render(<PlayerHarness frames={makeFrames(MAX_FRAMES + 50)} />);

    expect(screen.getByText(/Showing first 2,000 steps/i)).toBeInTheDocument();
    expect(screen.getByTestId("step-counter")).toHaveTextContent("Step 1 of 2000");
  });

  it("respects prefers-reduced-motion and allows manual toggle", () => {
    vi.stubGlobal(
      "matchMedia",
      vi.fn().mockImplementation(() => ({
        matches: true,
        addEventListener: vi.fn(),
        removeEventListener: vi.fn(),
      }))
    );

    render(<PlayerHarness frames={makeFrames(2)} />);
    expect(screen.getByTestId("reduced-state")).toHaveTextContent("reduced");

    fireEvent.click(screen.getByRole("button", { name: "Toggle reduced motion" }));
    expect(screen.getByTestId("reduced-state")).toHaveTextContent("animated");

    vi.unstubAllGlobals();
  });
});
