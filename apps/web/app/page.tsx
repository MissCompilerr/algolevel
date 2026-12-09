import Link from "next/link";
import { ArrowRight, Code2, Compass, FlaskConical, Play } from "lucide-react";
import { AppHeader } from "@/components/layout/AppHeader";

const FEATURED_ALGORITHMS = [
  {
    slug: "binary-search",
    title: "Binary Search",
    tag: "Array · O(log n)",
    description: "Visualize pointer narrowing, debug off-by-one bugs, and solve 3 practice drills.",
  },
  {
    slug: "bfs",
    title: "Breadth-First Search",
    tag: "Graph · O(V + E)",
    description: "Step through level-order queue traversal, shortest paths, and graph edge cases.",
  },
  {
    slug: "merge-sort",
    title: "Merge Sort",
    tag: "Recursion · O(n log n)",
    description: "Watch the divide-and-conquer recursion tree split and merge subarrays stably.",
  },
];

export default function HomePage() {
  return (
    <div className="flex flex-col min-h-screen">
      <AppHeader />

      <main className="flex-1 flex flex-col items-center justify-center px-6 max-w-5xl mx-auto py-16 w-full">
        <div className="text-center max-w-3xl">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-primary/10 border border-primary/20 text-primary text-xs font-medium mb-6">
            <span>Interactive Algorithm Learning · Visualizer, Debug Mode &amp; Practice</span>
          </div>

          <h1 className="text-4xl sm:text-6xl font-bold tracking-tight mb-6 bg-gradient-to-r from-foreground via-foreground/90 to-foreground/60 bg-clip-text text-transparent">
            Master Algorithms with Execution-Backed Visualizations
          </h1>

          <p className="text-lg text-foreground/60 max-w-2xl mx-auto mb-10 leading-relaxed">
            Explore the level map, step through Binary Search, BFS, and Merge Sort in real time,
            catch bugs with the Pyodide divergence debugger, and test yourself with practice
            drills.
          </p>

          <div className="flex flex-wrap items-center justify-center gap-4">
            <Link
              href="/map"
              className="inline-flex items-center gap-2 px-6 py-3 rounded-lg bg-primary text-primary-foreground font-medium hover:bg-primary/90 transition-colors shadow-lg shadow-primary/20"
            >
              <Compass className="h-4 w-4" />
              <span>Open Level Map</span>
              <ArrowRight className="h-4 w-4" />
            </Link>
            <Link
              href="/algorithms/binary-search"
              className="inline-flex items-center gap-2 px-6 py-3 rounded-lg bg-secondary text-secondary-foreground font-medium hover:bg-secondary/80 transition-colors border border-border"
            >
              <Play className="h-4 w-4" />
              <span>Try Binary Search</span>
            </Link>
            <Link
              href="/study"
              className="inline-flex items-center gap-2 px-6 py-3 rounded-lg bg-secondary/50 text-secondary-foreground font-medium hover:bg-secondary/80 transition-colors border border-border"
            >
              <FlaskConical className="h-4 w-4" />
              <span>Join Study</span>
            </Link>
          </div>
        </div>

        <section className="mt-16 grid gap-4 sm:grid-cols-3 w-full">
          {FEATURED_ALGORITHMS.map((algo) => (
            <Link
              key={algo.slug}
              href={`/algorithms/${algo.slug}`}
              className="group rounded-xl border border-border/60 bg-card/40 p-5 text-left hover:border-primary/50 hover:bg-card/80 transition-all"
            >
              <div className="flex items-center justify-between text-xs text-primary font-mono mb-2">
                <span>{algo.tag}</span>
                <Code2 className="h-4 w-4 opacity-60 group-hover:opacity-100" />
              </div>
              <h2 className="text-lg font-semibold mb-1.5 group-hover:text-primary transition-colors">
                {algo.title}
              </h2>
              <p className="text-sm text-foreground/60 leading-relaxed">{algo.description}</p>
            </Link>
          ))}
        </section>
      </main>

      <footer className="border-t border-border/40 py-6 px-6 text-center text-xs text-foreground/50 flex flex-wrap items-center justify-center gap-4">
        <span>AlgoLevel · Spring Boot 3 + Next.js 15 + D3.js + Pyodide</span>
        <span>·</span>
        <Link href="/about" className="hover:text-foreground underline">
          About
        </Link>
        <Link href="/privacy" className="hover:text-foreground underline">
          Privacy
        </Link>
        <Link href="/terms" className="hover:text-foreground underline">
          Terms
        </Link>
        <Link href="/status" className="hover:text-foreground underline">
          Status
        </Link>
      </footer>
    </div>
  );
}
