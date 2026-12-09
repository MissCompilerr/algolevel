"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { resolveApiUrl } from "@/lib/api-client";

interface ParticipantSummary {
  participantId: string;
  pseudonymousCode: string;
  assignedGroup: "A" | "B";
  consentedAt: string | null;
  consentVersion: string | null;
  preQuizScore: number | null;
  preQuizCompletedAt: string | null;
}

interface StudyQuestion {
  id: string;
  algorithmSlug: string;
  prompt: string;
  options: { key: string; text: string }[];
}

interface StudySession {
  sessionId: string;
  algorithmSlug: string;
  status: string;
  startedAt: string;
  learningEndedAt: string | null;
  passedAt: string | null;
  attemptsCount: number;
  firstAttemptScore: number | null;
  passingScore: number | null;
  timeToPassSeconds: number | null;
  assignedGroup: "A" | "B";
}

const PARTICIPANT_STORAGE_KEY = "algolevel_study_participant_id";

const CONTROL_RESOURCES: Record<
  string,
  { title: string; summary: string; keyPoints: string[]; pseudocode: string }
> = {
  "binary-search": {
    title: "Binary Search — Standard Reference Guide (Group A)",
    summary:
      "Binary search locates a target in a sorted array by repeatedly halving the [low..high] search interval.",
    keyPoints: [
      "Precondition: the array must be sorted in non-decreasing order.",
      "Compute mid = low + (high - low) / 2 to avoid integer overflow.",
      "If arr[mid] < target, discard the left half (low = mid + 1); if arr[mid] > target, discard the right half (high = mid - 1).",
      "For leftmost duplicate match, record mid and continue searching left (high = mid - 1).",
      "Terminates when low > high; worst-case time O(log n), ~11 comparisons for 1,024 elements.",
    ],
    pseudocode: `function binarySearch(arr, target):
  low = 0, high = arr.length - 1
  while low <= high:
    mid = low + floor((high - low) / 2)
    if arr[mid] == target: return mid
    if arr[mid] < target: low = mid + 1
    else: high = mid - 1
  return -1`,
  },
  "merge-sort": {
    title: "Merge Sort — Standard Reference Guide (Group A)",
    summary:
      "Merge sort uses Divide and Conquer: recursively split subarrays down to length <= 1, then merge sorted halves stably.",
    keyPoints: [
      "Base case: a subarray of length <= 1 is already sorted.",
      "Recursion depth is O(log n), and each level performs O(n) total merge work.",
      "Worst-case time complexity is O(n log n); auxiliary space complexity is O(n).",
      "Stability is preserved by picking left[i] first whenever left[i] <= right[j].",
    ],
    pseudocode: `function mergeSort(arr):
  if arr.length <= 1: return arr
  mid = floor(arr.length / 2)
  left = mergeSort(arr[0..mid])
  right = mergeSort(arr[mid..end])
  return merge(left, right)`,
  },
};

export default function StudyPage() {
  const [participantId, setParticipantId] = useState<string | null>(null);
  const [participant, setParticipant] = useState<ParticipantSummary | null>(null);
  const [sessions, setSessions] = useState<StudySession[]>([]);
  const [inviteCode, setInviteCode] = useState("");
  const [preQuiz, setPreQuiz] = useState<StudyQuestion[]>([]);
  const [preAnswers, setPreAnswers] = useState<Record<string, string>>({});
  const [activeAlgo, setActiveAlgo] = useState<"binary-search" | "merge-sort">("binary-search");
  const [activeSession, setActiveSession] = useState<StudySession | null>(null);
  const [studyQuiz, setStudyQuiz] = useState<StudyQuestion[]>([]);
  const [quizAnswers, setQuizAnswers] = useState<Record<string, string>>({});
  const [confidence, setConfidence] = useState<number>(4);
  const [feedback, setFeedback] = useState("");
  const [feedbackSaved, setFeedbackSaved] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    const saved = window.localStorage.getItem(PARTICIPANT_STORAGE_KEY);
    if (saved) {
      setParticipantId(saved);
      void refreshState(saved);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function refreshState(pid: string) {
    try {
      const res = await fetch(resolveApiUrl("/api/v1/study/me"), {
        headers: { "X-Study-Participant": pid },
      });
      if (!res.ok) return;
      const body = await res.json();
      setParticipant(body.data.participant);
      setSessions(body.data.sessions || []);
      const matching = (body.data.sessions || []).find(
        (s: StudySession) => s.algorithmSlug === activeAlgo
      );
      setActiveSession(matching || null);
    } catch {
      // Ignore initial load error
    }
  }

  async function handleRedeem(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const res = await fetch(resolveApiUrl("/api/v1/study/invites/redeem"), {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ code: inviteCode }),
      });
      const body = await res.json();
      if (!res.ok) throw new Error(body.detail || body.message || "Invalid invite code");
      window.localStorage.setItem(PARTICIPANT_STORAGE_KEY, body.data.participantId);
      setParticipantId(body.data.participantId);
      setParticipant(body.data);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to redeem invite");
    } finally {
      setLoading(false);
    }
  }

  async function handleConsent() {
    if (!participantId) return;
    setError(null);
    setLoading(true);
    try {
      const res = await fetch(resolveApiUrl("/api/v1/study/consent"), {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "X-Study-Participant": participantId,
        },
        body: JSON.stringify({ consentVersion: "v1.0" }),
      });
      const body = await res.json();
      if (!res.ok) throw new Error(body.detail || "Failed to record consent");
      setParticipant(body.data);
      const qRes = await fetch(resolveApiUrl("/api/v1/study/pre-quiz"), {
        headers: { "X-Study-Participant": participantId },
      });
      if (qRes.ok) {
        const qBody = await qRes.json();
        setPreQuiz(qBody.data || []);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : "Consent failed");
    } finally {
      setLoading(false);
    }
  }

  async function loadPreQuiz() {
    if (!participantId) return;
    const qRes = await fetch(resolveApiUrl("/api/v1/study/pre-quiz"), {
      headers: { "X-Study-Participant": participantId },
    });
    if (qRes.ok) {
      const qBody = await qRes.json();
      setPreQuiz(qBody.data || []);
    }
  }

  async function handlePreQuizSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!participantId) return;
    setError(null);
    setLoading(true);
    try {
      const res = await fetch(resolveApiUrl("/api/v1/study/pre-quiz/submit"), {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "X-Study-Participant": participantId,
        },
        body: JSON.stringify({ answers: preAnswers }),
      });
      const body = await res.json();
      if (!res.ok) throw new Error(body.detail || "Pre-quiz submission failed");
      await refreshState(participantId);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Pre-quiz failed");
    } finally {
      setLoading(false);
    }
  }

  async function handleStartSession() {
    if (!participantId) return;
    setError(null);
    setFeedbackSaved(false);
    setLoading(true);
    try {
      const res = await fetch(resolveApiUrl(`/api/v1/study/sessions/${activeAlgo}/start`), {
        method: "POST",
        headers: { "X-Study-Participant": participantId },
      });
      const body = await res.json();
      if (!res.ok) throw new Error(body.detail || "Could not start session");
      setActiveSession(body.data);
      await refreshState(participantId);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Start failed");
    } finally {
      setLoading(false);
    }
  }

  async function handleReadyForQuiz() {
    if (!participantId) return;
    setError(null);
    setLoading(true);
    try {
      const res = await fetch(
        resolveApiUrl(`/api/v1/study/sessions/${activeAlgo}/end-learning`),
        {
          method: "POST",
          headers: { "X-Study-Participant": participantId },
        }
      );
      const body = await res.json();
      if (!res.ok) throw new Error(body.detail || "Could not end learning phase");
      setActiveSession(body.data);

      const qRes = await fetch(resolveApiUrl(`/api/v1/study/sessions/${activeAlgo}/quiz`), {
        headers: { "X-Study-Participant": participantId },
      });
      const qBody = await qRes.json();
      setStudyQuiz(qBody.data || []);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load quiz");
    } finally {
      setLoading(false);
    }
  }

  async function handleSubmitStudyQuiz(e: React.FormEvent) {
    e.preventDefault();
    if (!participantId) return;
    setError(null);
    setLoading(true);
    try {
      const res = await fetch(
        resolveApiUrl(`/api/v1/study/sessions/${activeAlgo}/quiz/submit`),
        {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "X-Study-Participant": participantId,
          },
          body: JSON.stringify({ answers: quizAnswers }),
        }
      );
      const body = await res.json();
      if (!res.ok) throw new Error(body.detail || "Quiz submission failed");
      await refreshState(participantId);
      if (!body.data.passed && body.data.status !== "FAILED_MAX_ATTEMPTS") {
        setError(
          `Score: ${body.data.score}%. Passing is 70%. Attempt ${body.data.attemptsCount}/${body.data.maxAttempts} — you can retry right away.`
        );
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : "Quiz submit error");
    } finally {
      setLoading(false);
    }
  }

  async function handleFeedbackSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!participantId) return;
    const res = await fetch(resolveApiUrl(`/api/v1/study/sessions/${activeAlgo}/feedback`), {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "X-Study-Participant": participantId,
      },
      body: JSON.stringify({ confidenceRating: confidence, feedback }),
    });
    if (res.ok) setFeedbackSaved(true);
  }

  const control = CONTROL_RESOURCES[activeAlgo]!;

  return (
    <main className="mx-auto max-w-4xl px-4 py-10 text-slate-100">
      <div className="mb-8 flex items-center justify-between">
        <div>
          <h1 className="text-3xl font-bold tracking-tight">AlgoLevel Controlled Study</h1>
          <p className="mt-1 text-sm text-slate-400">
            Pseudonymous learning-time evaluation (`binary-search` & `merge-sort`)
          </p>
        </div>
        {participant && (
          <span className="rounded-full border border-slate-700 bg-slate-900 px-3 py-1 text-xs font-mono text-sky-300">
            {participant.pseudonymousCode} • Group {participant.assignedGroup}
          </span>
        )}
      </div>

      {error && (
        <div
          role="alert"
          className="mb-6 rounded-lg border border-rose-500/50 bg-rose-950/50 p-3 text-sm text-rose-200"
        >
          {error}
        </div>
      )}

      {!participant && (
        <form
          onSubmit={handleRedeem}
          className="rounded-xl border border-slate-800 bg-slate-900/70 p-6 space-y-4"
        >
          <h2 className="text-lg font-semibold">1. Enter Single-Use Invite Code</h2>
          <p className="text-sm text-slate-400">
            No email or account registration is required. Enter the study code provided by your
            coordinator.
          </p>
          <div className="flex gap-3">
            <input
              type="text"
              value={inviteCode}
              onChange={(e) => setInviteCode(e.target.value)}
              placeholder="STUDY-XXXX-XXXX"
              required
              className="flex-1 rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm uppercase tracking-wider"
            />
            <button
              type="submit"
              disabled={loading}
              className="rounded-lg bg-sky-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-sky-400 disabled:opacity-50"
            >
              Join Study
            </button>
          </div>
        </form>
      )}

      {participant && !participant.consentedAt && (
        <section className="rounded-xl border border-slate-800 bg-slate-900/70 p-6 space-y-4">
          <h2 className="text-lg font-semibold">2. Informed Consent (v1.0)</h2>
          <ul className="list-disc pl-5 space-y-1.5 text-sm text-slate-300">
            <li>
              <strong>What is measured:</strong> pre-quiz score, server-measured time from clicking{" "}
              <em>Start learning</em> to passing the quiz (&ge; 70%), attempt count, and a 1–5
              confidence rating.
            </li>
            <li>
              <strong>Privacy:</strong> your data is stored strictly under your pseudonymous code (
              <code>{participant.pseudonymousCode}</code>) with no name or email.
            </li>
            <li>
              <strong>Voluntary:</strong> participation is completely voluntary and you may withdraw
              or request deletion of your code at any time.
            </li>
          </ul>
          <button
            type="button"
            onClick={handleConsent}
            disabled={loading}
            className="rounded-lg bg-emerald-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-emerald-400"
          >
            I Consent &amp; Continue to Pre-Quiz
          </button>
        </section>
      )}

      {participant && participant.consentedAt && !participant.preQuizCompletedAt && (
        <form
          onSubmit={handlePreQuizSubmit}
          className="rounded-xl border border-slate-800 bg-slate-900/70 p-6 space-y-6"
        >
          <div className="flex items-center justify-between">
            <h2 className="text-lg font-semibold">3. Baseline Pre-Quiz</h2>
            {preQuiz.length === 0 && (
              <button
                type="button"
                onClick={loadPreQuiz}
                className="text-xs underline text-sky-400"
              >
                Load Questions
              </button>
            )}
          </div>
          {preQuiz.map((q, idx) => (
            <fieldset key={q.id} className="space-y-2 border-b border-slate-800 pb-4">
              <legend className="text-sm font-medium text-slate-200">
                {idx + 1}. {q.prompt}
              </legend>
              <div className="grid gap-2 sm:grid-cols-2">
                {q.options.map((opt) => (
                  <label
                    key={opt.key}
                    className="flex cursor-pointer items-center gap-2 rounded-lg border border-slate-700 bg-slate-950/60 p-2.5 text-sm hover:border-sky-500"
                  >
                    <input
                      type="radio"
                      name={q.id}
                      value={opt.key}
                      required
                      checked={preAnswers[q.id] === opt.key}
                      onChange={() => setPreAnswers((prev) => ({ ...prev, [q.id]: opt.key }))}
                    />
                    <span>{opt.text}</span>
                  </label>
                ))}
              </div>
            </fieldset>
          ))}
          {preQuiz.length > 0 && (
            <button
              type="submit"
              disabled={loading}
              className="rounded-lg bg-sky-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-sky-400"
            >
              Submit Pre-Quiz
            </button>
          )}
        </form>
      )}

      {participant && participant.preQuizCompletedAt && (
        <section className="space-y-6">
          <div className="flex gap-2">
            {(["binary-search", "merge-sort"] as const).map((slug) => {
              const s = sessions.find((item) => item.algorithmSlug === slug);
              return (
                <button
                  key={slug}
                  type="button"
                  onClick={() => {
                    setActiveAlgo(slug);
                    setActiveSession(s || null);
                    setStudyQuiz([]);
                    setQuizAnswers({});
                    setFeedbackSaved(false);
                  }}
                  className={`rounded-lg border px-4 py-2 text-sm font-medium ${
                    activeAlgo === slug
                      ? "border-sky-500 bg-sky-500/20 text-sky-200"
                      : "border-slate-700 bg-slate-900 text-slate-300"
                  }`}
                >
                  {slug} {s ? `(${s.status})` : ""}
                </button>
              );
            })}
          </div>

          {!activeSession && (
            <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-6 space-y-4">
              <h2 className="text-lg font-semibold">
                Ready to start learning <code>{activeAlgo}</code>?
              </h2>
              <p className="text-sm text-slate-400">
                Clicking <strong>Start learning</strong> starts the server timer for your{" "}
                <strong>Group {participant.assignedGroup}</strong> session.
              </p>
              <button
                type="button"
                onClick={handleStartSession}
                disabled={loading}
                className="rounded-lg bg-sky-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-sky-400"
              >
                Start learning
              </button>
            </div>
          )}

          {activeSession && activeSession.status === "IN_PROGRESS" && (
            <div className="rounded-xl border border-slate-800 bg-slate-900/70 p-6 space-y-4">
              {participant.assignedGroup === "A" ? (
                <>
                  <h2 className="text-lg font-semibold">{control.title}</h2>
                  <p className="text-sm text-slate-300">{control.summary}</p>
                  <ul className="list-disc pl-5 space-y-1 text-sm text-slate-300">
                    {control.keyPoints.map((pt) => (
                      <li key={pt}>{pt}</li>
                    ))}
                  </ul>
                  <pre className="overflow-x-auto rounded-lg bg-slate-950 p-4 text-xs text-sky-200">
                    {control.pseudocode}
                  </pre>
                </>
              ) : (
                <>
                  <h2 className="text-lg font-semibold">
                    Interactive Platform Learning (Group B)
                  </h2>
                  <p className="text-sm text-slate-300">
                    Explore the interactive visualizer, step-through controls, and code for{" "}
                    <code>{activeAlgo}</code>, then return here when you are ready for the quiz.
                  </p>
                  <Link
                    href={`/algorithms/${activeAlgo}`}
                    target="_blank"
                    className="inline-block rounded-lg border border-sky-500 px-4 py-2 text-sm font-semibold text-sky-300 hover:bg-sky-500/10"
                  >
                    Open {activeAlgo} Interactive Visualizer &rarr;
                  </Link>
                </>
              )}
              <div className="pt-2">
                <button
                  type="button"
                  onClick={handleReadyForQuiz}
                  disabled={loading}
                  className="rounded-lg bg-emerald-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-emerald-400"
                >
                  Ready for the quiz
                </button>
              </div>
            </div>
          )}

          {activeSession && activeSession.status === "READY_FOR_QUIZ" && (
            <form
              onSubmit={handleSubmitStudyQuiz}
              className="rounded-xl border border-slate-800 bg-slate-900/70 p-6 space-y-5"
            >
              <div className="flex items-center justify-between">
                <h2 className="text-lg font-semibold">Study Quiz ({activeAlgo})</h2>
                <span className="text-xs text-slate-400">
                  Attempt {activeSession.attemptsCount + 1} / 3 (Pass &ge; 70%)
                </span>
              </div>
              {studyQuiz.map((q, idx) => (
                <fieldset key={q.id} className="space-y-2 border-b border-slate-800 pb-4">
                  <legend className="text-sm font-medium text-slate-200">
                    {idx + 1}. {q.prompt}
                  </legend>
                  <div className="grid gap-2 sm:grid-cols-2">
                    {q.options.map((opt) => (
                      <label
                        key={opt.key}
                        className="flex cursor-pointer items-center gap-2 rounded-lg border border-slate-700 bg-slate-950/60 p-2.5 text-sm hover:border-sky-500"
                      >
                        <input
                          type="radio"
                          name={q.id}
                          value={opt.key}
                          required
                          checked={quizAnswers[q.id] === opt.key}
                          onChange={() =>
                            setQuizAnswers((prev) => ({ ...prev, [q.id]: opt.key }))
                          }
                        />
                        <span>{opt.text}</span>
                      </label>
                    ))}
                  </div>
                </fieldset>
              ))}
              <button
                type="submit"
                disabled={loading}
                className="rounded-lg bg-sky-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-sky-400"
              >
                Submit Quiz Attempt
              </button>
            </form>
          )}

          {activeSession &&
            (activeSession.status === "PASSED" ||
              activeSession.status === "FAILED_MAX_ATTEMPTS") && (
              <form
                onSubmit={handleFeedbackSubmit}
                className="rounded-xl border border-slate-800 bg-slate-900/70 p-6 space-y-4"
              >
                <h2 className="text-lg font-semibold">
                  Session {activeSession.status} ({activeAlgo})
                </h2>
                <p className="text-sm text-slate-300">
                  Attempts: {activeSession.attemptsCount} &bull; First-attempt score:{" "}
                  {activeSession.firstAttemptScore ?? "—"}% &bull; Time to pass:{" "}
                  {activeSession.timeToPassSeconds !== null
                    ? `${activeSession.timeToPassSeconds}s`
                    : "—"}
                </p>
                {!feedbackSaved ? (
                  <>
                    <div className="space-y-1">
                      <label className="block text-sm font-medium">
                        How confident do you feel applying {activeAlgo}? (1 = low, 5 = high)
                      </label>
                      <select
                        value={confidence}
                        onChange={(e) => setConfidence(Number(e.target.value))}
                        className="rounded-lg border border-slate-700 bg-slate-950 px-3 py-2 text-sm"
                      >
                        {[1, 2, 3, 4, 5].map((n) => (
                          <option key={n} value={n}>
                            {n}
                          </option>
                        ))}
                      </select>
                    </div>
                    <div className="space-y-1">
                      <label className="block text-sm font-medium">
                        Optional comment (never stored in telemetry events)
                      </label>
                      <textarea
                        value={feedback}
                        onChange={(e) => setFeedback(e.target.value)}
                        rows={3}
                        className="w-full rounded-lg border border-slate-700 bg-slate-950 p-2 text-sm"
                      />
                    </div>
                    <button
                      type="submit"
                      className="rounded-lg bg-emerald-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-emerald-400"
                    >
                      Submit Confidence &amp; Finish
                    </button>
                  </>
                ) : (
                  <p className="text-sm text-emerald-400">
                    Thank you! Your response has been recorded under{" "}
                    <code>{participant.pseudonymousCode}</code>.
                  </p>
                )}
              </form>
            )}
        </section>
      )}
    </main>
  );
}
