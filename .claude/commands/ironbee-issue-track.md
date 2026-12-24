---
argument-hint: "[<provider>] [read:<ref> | report:<ref> | <ref> [scenario:<name> [args:{...}]] | <free integration instruction>]"
description: Work an issue-tracker ticket end-to-end via the ironbee-issue-tracker sub-agent. Default (a bare <ref>) runs the FULL LOOP — read the ticket, verify against its acceptance criteria via the ironbee-verifier, report the outcome + evidence back to the ticket. `read:<ref>` only reads it; `report:<ref>` only reports the LAST verification (never re-verifies); a free-form integration instruction (search / create bug / transition / comment) runs as-is. An optional leading provider name (`github`) picks the tracker when several are configured.
disable-model-invocation: true
---

# IronBee Track

Operate the project's issue tracker by **delegating to the `ironbee-issue-tracker` sub-agent** — you never
call the integration tools yourself. In the full loop you also delegate the verification to the
`ironbee-verifier` sub-agent (exactly like `/ironbee-verify`); the integration and verifier meet on the
same cycle through the shared session state, so you never relay ids between them.

**Await every sub-agent in THIS turn — do not background them.** The full loop is strictly
sequential: read → verify → report.

## Provider (optional leading first word)

`$ARGUMENTS` may begin with an issue-tracker provider name (`github`, case-insensitive) — a
first-class selector, separate from the ref, so it works for every mode (including ref-less ad-hoc
instructions). If the FIRST word is one of those provider names, **consume it**: pass a
`Provider: <id>` line (lowercased) to EVERY `ironbee-issue-tracker` spawn below, and treat the REST
of the line as the normal `[read:|report:]<ref-or-instruction>`. Otherwise pass no `Provider:` line
— the sub-agent then uses the only configured provider, or, when SEVERAL are configured, hands back a
provider-selection question; ask the user which and re-delegate with `Provider: <id>` (exactly like
the multiple-candidates case below).

## Mode (dispatch on the arguments)

> Arguments: `$ARGUMENTS`

- **`read:<ref>`** → ticket intake only. Spawn the integration with operation `read` and the `<ref>`;
  relay its digest. STOP — no verifier, no report.
- **`report:<ref>`** → report-only. Spawn the integration with operation `report` and the `<ref>`.
  It reports the LAST verification that ran in this session; if none ran, it answers "nothing to
  report — verify first" — relay that and suggest the full loop. It NEVER re-verifies (a re-run
  might not reproduce the verified state, so it couldn't collect the real evidence).
- **A bare `<ref>`** (an issue key like `PROJ-123`, or a short noun phrase naming a ticket) →
  the **FULL LOOP** (below). An optional trailing `scenario:<name|description> [args:{...}]` tail
  is relayed to the VERIFIER step verbatim (same grammar as `/ironbee-verify`).
- **An imperative integration instruction** ("create a bug for …", "find my open QA tickets", "move
  PROJ-9 to Done") → **ad-hoc**: spawn the integration with the instruction as-is and relay its result.
- Bare-form judgment call: "names an existing ticket" → full loop; "tells the integration to DO
  something" → ad-hoc. When genuinely ambiguous, ask the user.

`<ref>` may be an exact key or free text — the integration resolves it (the provider's search tool).
When it returns MULTIPLE candidates instead of proceeding, present them to the user, ask which
one, and re-delegate with the chosen key.

## Full loop — read, verify, report

1. **Read** — spawn `ironbee-issue-tracker` (Agent tool, `subagent_type: "ironbee-issue-tracker"`):
   > Operation: read
   > Provider: \<the selected provider id, when one was given\>
   > Ref: \<the `<ref>`\>
   Relay nothing yet — you need its digest: the resolved key, summary, and the **acceptance
   criteria**. (Multiple candidates → ask the user, re-delegate, then continue.)
2. **Verify** — spawn `ironbee-verifier` exactly as `/ironbee-verify` does, passing the ticket's
   acceptance criteria as the scenario intent:
   > Verify the current code changes against this ticket's acceptance criteria:
   > \<the criteria from step 1, verbatim\>
   > \<`Saved scenario: <ref>` + optional `args: {JSON}` line — ONLY when a `scenario:` tail was given\>
   The verifier runs the cycle and submits the verdict in this shared session.
3. **Report** — spawn `ironbee-issue-tracker` again:
   > Operation: report
   > Provider: \<the same provider id as step 1, when one was given\>
   > Ref: \<the resolved key from step 1\>
   > Verdict: \<the verifier's verdict summary from step 2 — status, what was verified, issues\>
   The integration recovers this cycle's captured evidence itself (`ironbee hook verification-artifacts`) and
   posts the report; when integration writes are disabled it returns the composed report instead —
   show that to the user.
4. **Relay** a compact wrap-up: ticket, verdict, what was reported/attached.

A FAIL verdict does not abort the loop — report it honestly (step 3 posts the fail + evidence),
then tell the user what failed. Fixing is the user's call (suggest `/ironbee-verify fix` for the
repair loop; re-report afterwards with `report:<key>`).
