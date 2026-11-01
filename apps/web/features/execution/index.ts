// Execution feature module (code execution orchestrator, trace step receiver)
export interface ExecutionRequest {
  code: string;
  language: "python" | "java" | "cpp";
}

export interface TraceStep {
  line: number;
  event: "line" | "call" | "return" | "exception";
  variables: Record<string, unknown>;
  stdout?: string;
}

