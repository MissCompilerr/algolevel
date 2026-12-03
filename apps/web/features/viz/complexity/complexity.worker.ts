import { runComplexityBenchmark, type ComplexityCase } from "./benchmarkEngine";

self.onmessage = (event: MessageEvent<{ slug: string; caseType: ComplexityCase }>) => {
  const { slug, caseType } = event.data;
  const result = runComplexityBenchmark(slug, caseType);
  self.postMessage(result);
};
