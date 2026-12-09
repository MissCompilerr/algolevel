import React from "react";
import Link from "next/link";

export default function PrivacyPage() {
  return (
    <main className="mx-auto max-w-3xl px-4 py-12 text-slate-100 space-y-6">
      <h1 className="text-3xl font-bold tracking-tight">Privacy Policy</h1>
      <p className="text-sm text-slate-400">Effective Date: 2026-12-09 (matches ADR-024)</p>

      <section className="space-y-2 text-sm text-slate-300">
        <h2 className="text-lg font-semibold text-slate-100">1. What We Collect</h2>
        <p>
          AlgoLevel collects account details (email and password hash, or OAuth subject) when you
          voluntarily register, plus pseudonymous learning events (<code>viz_*</code>,{" "}
          <code>quiz_*</code>, <code>debug_*</code>, <code>problem_*</code>, <code>study_*</code>)
          to measure algorithm learning outcomes.
        </p>
        <p>
          <strong>We never store names, emails, or your source code in analytics events.</strong>
        </p>
      </section>

      <section className="space-y-2 text-sm text-slate-300">
        <h2 className="text-lg font-semibold text-slate-100">2. Analytics Consent</h2>
        <p>
          You can click <strong>Decline</strong> on the analytics banner at any time. Declining stops
          all non-essential client telemetry while keeping the visualizer, debugger, and practice
          problems 100% functional.
        </p>
      </section>

      <section className="space-y-2 text-sm text-slate-300">
        <h2 className="text-lg font-semibold text-slate-100">3. Retention &amp; Deletion</h2>
        <p>
          Raw analytics events older than <strong>180 days</strong> are automatically deleted by a
          scheduled retention job. Study participants join with single-use invite codes and
          pseudonymous IDs (<code>P-XXXXXX</code>). To request deletion of your account or study
          records, open an issue or contact the maintainer via the repository.
        </p>
      </section>

      <div className="pt-4">
        <Link href="/about" className="text-sm text-sky-400 underline">
          About AlgoLevel &amp; Feedback &rarr;
        </Link>
      </div>
    </main>
  );
}
