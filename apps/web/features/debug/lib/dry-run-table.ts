import type { DivergenceReport } from "./divergence-engine";
import type { TraceResult } from "../worker/tracer.worker";

export interface DryRunRow {
  stepIndex: number;
  line: number;
  func: string;
  event: string;
  vars: Record<string, string>;
  expected?: string;
  actual?: string;
  isDivergedStep?: boolean;
}

export interface DryRunTableData {
  columns: string[];
  rows: DryRunRow[];
  hasDivergenceColumns: boolean;
}

function formatCell(value: unknown): string {
  if (value === undefined) return "";
  if (value === null) return "None";
  if (typeof value === "boolean") return value ? "True" : "False";
  if (typeof value === "string") return value;
  try {
    return JSON.stringify(value);
  } catch {
    return String(value);
  }
}

export function buildDryRunTable(
  result: TraceResult,
  divergence?: DivergenceReport | null,
  maxRows = 200
): DryRunTableData {
  const sliced = result.steps.slice(0, maxRows);
  const varSet = new Set<string>();
  for (const step of sliced) {
    for (const key of Object.keys(step.locals)) {
      varSet.add(key);
    }
  }
  const columns = Array.from(varSet).slice(0, 12);
  const hasDivergenceColumns = Boolean(divergence?.hasDivergence);

  const rows: DryRunRow[] = sliced.map((step) => {
    const vars: Record<string, string> = {};
    for (const col of columns) {
      vars[col] = col in step.locals ? formatCell(step.locals[col]) : "";
    }
    const isDivergedStep =
      hasDivergenceColumns && divergence?.stepIndex !== null && step.i === divergence?.stepIndex;

    return {
      stepIndex: step.i,
      line: step.line,
      func: step.func,
      event: step.event,
      vars,
      expected: isDivergedStep ? formatCell(divergence?.expected) : undefined,
      actual: isDivergedStep ? formatCell(divergence?.actual) : undefined,
      isDivergedStep,
    };
  });

  return { columns, rows, hasDivergenceColumns };
}

function escapeMarkdown(cell: string): string {
  return cell.replace(/\\/g, "\\\\").replace(/\|/g, "\\|").replace(/\r?\n/g, " ");
}

function escapeCsv(cell: string): string {
  if (/[",\r\n]/.test(cell)) {
    return `"${cell.replace(/"/g, '""')}"`;
  }
  return cell;
}

export function dryRunToMarkdown(table: DryRunTableData): string {
  const headers = [
    "Step",
    "Line",
    "Func",
    "Event",
    ...table.columns,
    ...(table.hasDivergenceColumns ? ["Expected", "Actual"] : []),
  ];
  const sep = headers.map(() => "---");
  const lines = [`| ${headers.map(escapeMarkdown).join(" | ")} |`, `| ${sep.join(" | ")} |`];

  for (const row of table.rows) {
    const cells = [
      String(row.stepIndex + 1),
      String(row.line),
      row.func,
      row.event,
      ...table.columns.map((c) => row.vars[c] ?? ""),
      ...(table.hasDivergenceColumns ? [row.expected ?? "", row.actual ?? ""] : []),
    ];
    lines.push(`| ${cells.map(escapeMarkdown).join(" | ")} |`);
  }

  return lines.join("\n");
}

export function dryRunToCsv(table: DryRunTableData): string {
  const headers = [
    "Step",
    "Line",
    "Func",
    "Event",
    ...table.columns,
    ...(table.hasDivergenceColumns ? ["Expected", "Actual"] : []),
  ];
  const lines = [headers.map(escapeCsv).join(",")];

  for (const row of table.rows) {
    const cells = [
      String(row.stepIndex + 1),
      String(row.line),
      row.func,
      row.event,
      ...table.columns.map((c) => row.vars[c] ?? ""),
      ...(table.hasDivergenceColumns ? [row.expected ?? "", row.actual ?? ""] : []),
    ];
    lines.push(cells.map(escapeCsv).join(","));
  }

  return lines.join("\n");
}
