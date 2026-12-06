import { fireEvent, render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { CodeEditorPanel } from "../components/CodeEditorPanel";

vi.mock("next-themes", () => ({
  useTheme: () => ({ resolvedTheme: "dark" }),
}));

vi.mock("@monaco-editor/react", () => ({
  default: ({
    value,
    language,
    onChange,
  }: {
    value: string;
    language: string;
    onChange?: (val: string) => void;
  }) => (
    <textarea
      aria-label={`Monaco ${language}`}
      value={value}
      onChange={(e) => onChange?.(e.target.value)}
    />
  ),
}));

const STARTER = {
  python: "def binary_search():\n    pass",
  java: "class Solution {}",
  cpp: "int main() { return 0; }",
};

describe("CodeEditorPanel", () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it("switches languages, shows Python-only debug notice on Java/C++, and autosaves/resets", async () => {
    render(
      <CodeEditorPanel algorithmSlug="binary-search" starterCode={STARTER} actorId="user-1" />
    );

    const pyEditor = await screen.findByLabelText("Monaco python");
    expect(pyEditor).toHaveValue(STARTER.python);

    fireEvent.change(pyEditor, { target: { value: "x = 99" } });
    expect(window.localStorage.getItem("algolevel:editor:user-1:binary-search:python")).toBe(
      "x = 99"
    );

    // Reset restores starter code and clears localStorage entry
    fireEvent.click(screen.getByRole("button", { name: "Reset" }));
    expect(pyEditor).toHaveValue(STARTER.python);
    expect(window.localStorage.getItem("algolevel:editor:user-1:binary-search:python")).toBeNull();

    // Switch to Java -> shows Python-only debug notice & disables Run & Trace
    fireEvent.click(screen.getByRole("tab", { name: "Java" }));
    expect(screen.getByRole("note")).toHaveTextContent(
      /Animation Debug Mode runs Python in-browser via Pyodide/i
    );
    expect(screen.getByRole("button", { name: /Run & Trace/i })).toBeDisabled();
  });
});
