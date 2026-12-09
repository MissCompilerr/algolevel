import React from "react";
import Link from "next/link";

export default function TermsPage() {
  return (
    <main className="mx-auto max-w-3xl px-4 py-12 text-slate-100 space-y-6">
      <h1 className="text-3xl font-bold tracking-tight">Terms of Use</h1>
      <p className="text-sm text-slate-400">Effective Date: 2026-12-09</p>
      <section className="space-y-3 text-sm text-slate-300">
        <p>
          AlgoLevel is an educational algorithm learning platform and research study instrument.
          Service availability is best-effort on free-tier infrastructure.
        </p>
        <p>
          Please do not submit abusive workloads or attempt to circumvent sandbox, rate-limit, or
          authentication controls. Practice code runs locally in your browser via Pyodide or in an
          isolated judge sandbox when enabled.
        </p>
      </section>
      <div className="pt-4">
        <Link href="/privacy" className="text-sm text-sky-400 underline">
          Privacy Policy &rarr;
        </Link>
      </div>
    </main>
  );
}
