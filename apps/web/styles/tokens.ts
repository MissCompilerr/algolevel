// AlgoLevel Design Tokens: Colors, Radii, Shadows, Transitions
export const tokens = {
  colors: {
    background: "hsl(var(--background))",
    foreground: "hsl(var(--foreground))",
    card: "hsl(var(--card))",
    border: "hsl(var(--border))",
    primary: "hsl(var(--primary))",
    secondary: "hsl(var(--secondary))",
    status: {
      ok: "hsl(var(--status-ok))",
      error: "hsl(var(--status-error))",
      changed: "hsl(var(--status-changed))",
      action: "hsl(var(--status-action))",
    },
  },
  radii: {
    sm: "0.375rem",
    md: "0.5rem",
    lg: "0.75rem",
    xl: "1rem",
    full: "9999px",
  },
  typography: {
    fontSans:
      '-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif',
    fontMono:
      'ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, "Liberation Mono", "Courier New", monospace',
  },
} as const;

