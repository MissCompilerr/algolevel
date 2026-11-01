import Link from "next/link";
import { Terminal, Activity, ArrowRight, ShieldCheck } from "lucide-react";

export default function HomePage() {
  return (
    <div className="flex flex-col min-h-screen">
      {/* Header */}
      <header className="border-b border-border/40 backdrop-blur-sm px-6 py-4 flex items-center justify-between">
        <div className="flex items-center gap-3">
          <div className="h-8 w-8 rounded-lg bg-primary/20 flex items-center justify-center text-primary font-bold text-lg">
            AL
          </div>
          <span className="font-semibold text-lg tracking-tight">AlgoLevel</span>
        </div>
        <nav className="flex items-center gap-4">
          <Link
            href="/status"
            className="flex items-center gap-2 text-sm text-foreground/70 hover:text-foreground transition-colors"
          >
            <Activity className="h-4 w-4 text-emerald-400" />
            <span>System Status</span>
          </Link>
        </nav>
      </header>

      {/* Hero */}
      <main className="flex-1 flex flex-col items-center justify-center px-6 text-center max-w-4xl mx-auto py-16">
        <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-primary/10 border border-primary/20 text-primary text-xs font-medium mb-6">
          <ShieldCheck className="h-3.5 w-3.5" />
          <span>Phase 1 Foundation · Production-Grade Monorepo</span>
        </div>

        <h1 className="text-4xl sm:text-6xl font-bold tracking-tight mb-6 bg-gradient-to-r from-foreground via-foreground/90 to-foreground/60 bg-clip-text text-transparent">
          Master Algorithms with Execution-Backed Visualizations
        </h1>

        <p className="text-lg text-foreground/60 max-w-2xl mb-10 leading-relaxed">
          Step through Binary Search, BFS, and Merge Sort line-by-line with
          real Python tracing, animated state progression, and interactive drills.
        </p>

        <div className="flex flex-wrap items-center justify-center gap-4">
          <Link
            href="/status"
            className="inline-flex items-center gap-2 px-6 py-3 rounded-lg bg-primary text-primary-foreground font-medium hover:bg-primary/90 transition-colors shadow-lg shadow-primary/20"
          >
            <Activity className="h-4 w-4" />
            <span>Check API Connection</span>
            <ArrowRight className="h-4 w-4" />
          </Link>
          <a
            href="http://localhost:8080/swagger-ui"
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center gap-2 px-6 py-3 rounded-lg bg-secondary text-secondary-foreground font-medium hover:bg-secondary/80 transition-colors border border-border"
          >
            <Terminal className="h-4 w-4" />
            <span>OpenAPI Docs</span>
          </a>
        </div>
      </main>

      {/* Footer */}
      <footer className="border-t border-border/40 py-6 text-center text-xs text-foreground/40">
        AlgoLevel Monorepo · Modular Monolith (Spring Boot 3) + Next.js 14 + Piston Sandbox
      </footer>
    </div>
  );
}

