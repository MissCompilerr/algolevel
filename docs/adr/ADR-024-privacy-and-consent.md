# ADR-024: Study Privacy, Consent, and Data Retention

- **Status**: Accepted
- **Date**: 2026-12-09
- **Context**: Both general product analytics and the Phase 11 classmate study collect behavioral timing and quiz performance data.

## Decision

1. **Pseudonymization**: Study participants are identified exclusively by server-generated `pseudonymous_code` (e.g., `P-XXXXXX`) linked to single-use invite codes. No names, emails, or account credentials are required or stored in study tables or `analytics_events`.
2. **Two-Tier Consent**:
   - **Site Analytics Banner**: Users can Accept or Decline non-essential analytics. Declining immediately stops client event queueing/transmission while leaving all learning, visualizer, debug, and practice features 100% functional.
   - **Study Consent Screen**: Study participants must explicitly accept the versioned consent text (stating what is measured, voluntary participation, withdrawal, and deletion contact) before starting the pre-quiz.
3. **Retention & Deletion**:
   - Raw `analytics_events` older than `180` days are automatically purged by a scheduled retention job.
   - Study comments (`study_responses.feedback`) are stored separately from `analytics_events` and never included in telemetry.
   - Participants can request deletion of their pseudonymous records by contacting the project maintainer with their `pseudonymous_code`.
4. **Institutional Approval Note**: Classmate evaluation is voluntary, anonymous/pseudonymous, and conducted as an educational tool usability study; faculty guide sign-off is documented in `docs/study-protocol.md` prior to recruitment.

## Consequences

- `analytics_events` never stores email addresses, free-text comments, or user code.
