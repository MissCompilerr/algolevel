// Content feature module (learning tracks, algorithms, theory content)
export interface AlgorithmContent {
  slug: "binary-search" | "bfs" | "merge-sort";
  title: string;
  category: string;
  difficulty: "beginner" | "intermediate" | "advanced";
}

