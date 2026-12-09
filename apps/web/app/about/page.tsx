import React from "react";
import Link from "next/link";

export default function AboutPage() {
  return (
    <main className="mx-auto max-w-3xl px-4 py-12 text-slate-100 space-y-6">
      <h1 className="text-3xl font-bold tracking-tight">About AlgoLevel</h1>
      <p className="text-sm text-slate-300">
        AlgoLevel pairs execution-backed algorithm visualizations with a two-stage divergence
        debugger, GfG-style practice problems, and a controlled learning study instrument.
      </p>

      <section className="space-y-2 text-sm text-slate-300">
        <h2 className="text-lg font-semibold text-slate-100">Architecture Stack</h2>
        <ul className="list-disc pl-5 space-y-1">
          <li>Frontend: Next.js 15, React, Tailwind CSS, D3.js, Monaco, Pyodide Web Worker</li>
          <li>Backend: Java 21, Spring Boot 3.3+, Flyway, ArchUnit, Micrometer</li>
          <li>Data &amp; Cache: Neon PostgreSQL (Singapore) + Upstash Redis + Caffeine L1</li>
        </ul>
      </section>

      <section className="space-y-2 text-sm text-slate-300">
        <h2 className="text-lg font-semibold text-slate-100">Links &amp; Feedback</h2>
        <ul className="list-disc pl-5 space-y-1">
          <li>
            Repository &amp; Bug Reports:{" "}
            <a
              href="https://github.com/MissCompilerr/algolevel/issues"
              target="_blank"
              rel="noreferrer"
              className="text-sky-400 underline"
            >
              github.com/MissCompilerr/algolevel/issues
            </a>
          </li>
          <li>
            Live System Status:{" "}
            <Link href="/status" className="text-sky-400 underline">
              /status
            </Link>
          </li>
          <li>
            Legal:{" "}
            <Link href="/privacy" className="text-sky-400 underline">
              Privacy Policy
            </Link>{" "}
            &bull;{" "}
            <Link href="/terms" className="text-sky-400 underline">
              Terms
            </Link>
          </li>
        </ul>
      </section>
    </main>
  );
}
