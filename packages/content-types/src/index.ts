/**
 * Canonical TypeScript types matching docs/schemas/algorithm.v1.json.
 */

export type WorldSlug = "dsa" | "daa";
export type DifficultyLevel = "beginner" | "intermediate" | "advanced";
export type RendererType = "array" | "graph" | "recursion-tree";
export type QuizDifficulty = "easy" | "medium" | "hard";

export interface AlgorithmIdentity {
  slug: string;
  title: string;
  world: WorldSlug;
  category: string;
  difficulty: DifficultyLevel;
  tags: string[];
  prerequisites: string[];
  order: number;
}

export interface ComplexityInfo {
  best: string;
  average: string;
  worst: string;
  space: string;
  recurrence?: string;
}

export interface AlgorithmConcept {
  summary: string;
  intuition: string;
  real_world_uses: string[];
  complexity: ComplexityInfo;
  common_mistakes: string[];
}

export interface LegendItem {
  key: string;
  label: string;
  color: string;
}

export interface VisualizationConfig {
  renderer: RendererType;
  default_input: Record<string, unknown>;
  input_constraints: Record<string, unknown>;
  legend: LegendItem[];
}

export interface CodeEntry {
  source: string;
  line_explanations: Record<string, string>;
  line_map: Record<string, number>;
}

export interface AlgorithmCodeSet {
  python: CodeEntry;
  java: CodeEntry;
  cpp: CodeEntry;
}

export interface ReferenceTestCase {
  label: string;
  input: unknown;
  expected_output: unknown;
}

export interface ReferenceSolution {
  language: "python";
  source: string;
  semantic_state_vars: string[];
  test_inputs: ReferenceTestCase[];
}

export interface LanguageNote {
  title: string;
  notes: string;
  standard_library: string;
  gotchas: string[];
}

export interface LearnInLanguages {
  python: LanguageNote;
  java: LanguageNote;
  cpp: LanguageNote;
}

export interface QuizOption {
  key: string;
  text: string;
}

export interface QuizQuestion {
  id: string;
  prompt: string;
  options: QuizOption[];
  correct_option_key: string;
  explanation: string;
  difficulty: QuizDifficulty;
}

export interface PracticeTestCase {
  label: string;
  input: unknown;
  expected_output: unknown;
  is_hidden: boolean;
}

export interface PracticeProblem {
  slug: string;
  title: string;
  difficulty: QuizDifficulty;
  prompt_md: string;
  input_format: string;
  output_format: string;
  constraints: string[];
  starter_code: {
    python: string;
    java: string;
    cpp: string;
  };
  reference_solution: {
    python: string;
    java: string;
    cpp: string;
  };
  hints: string[];
  test_cases: PracticeTestCase[];
}

export interface AlgorithmContentV1 {
  schema_version: 1;
  reviewed_by: string | null;
  identity: AlgorithmIdentity;
  concept: AlgorithmConcept;
  visualization: VisualizationConfig;
  code: AlgorithmCodeSet;
  reference: ReferenceSolution;
  learn_in_languages: LearnInLanguages;
  quiz: QuizQuestion[];
  practice: PracticeProblem[];
}
