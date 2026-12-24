---
argument-hint: "[fix|report] [scenario text | path to scenario file]"
description: Delegate verification of the current code changes to the ironbee-verifier sub-agent. Default is verify-only (report the verdict and stop); a leading `fix` argument adds the fix-and-re-verify loop until pass. Optionally pass a custom scenario (inline text / file path) defining what to verify.
disable-model-invocation: true
---

# IronBee Verify

Verify the current code changes by **delegating to the `ironbee-verifier` sub-agent**. It drives the verification tools out-of-band in this **shared session** and returns a verdict summary — so the heavy devtools output (DOM, console, screenshots) stays in its context, not yours. **You do not run the verification tools yourself**: you resolve the mode and scenario (below), spawn the verifier, and relay its result. The gate still runs every active cycle and all must pass for `status: pass`.

## Mode

The FIRST whitespace-delimited token of the arguments selects the mode; everything after it is the scenario:

- `fix` → **verify-and-fix**: on a fail verdict, fix the reported issues and re-delegate until the verdict passes.
- `report` → **verify-only** (the explicit form of the default).
- Anything else, or no arguments → **verify-only** (default), and the WHOLE argument string is the scenario.

**Verify-only** means: relay the verdict and STOP — do **not** edit code, do **not** re-delegate on fail. The fail verdict is still submitted and recorded (that's the point — an honest status report). If the user wants the issues repaired, suggest `/ironbee-verify fix`. One caveat (enforce mode): if code was edited earlier in THIS turn, the Stop gate may still block on the fail verdict and demand fixes — follow the gate then; the mode token never overrides enforcement.

## Verification scenario

> Mode + scenario argument: `$ARGUMENTS`
> *(strip a leading `fix` / `report` mode token first — the remainder is the scenario part)*

The scenario part (after the optional mode token) is one of two forms:

- **A free-text scenario** — inline text describing what to verify. Authoritative: the verifier exercises exactly what it names (replaces the default "exercise the changed pages/endpoints").
- **A file path** — read that file yourself and pass its **contents** to the verifier (it has no file-read tool). If the path doesn't resolve, stop and report `scenario file not found: <path>` and ask how to proceed — don't delegate the literal path.

**If no scenario part is supplied**, the verifier exercises the changed pages/endpoints per the active cycles.

> **This command does NOT run SAVED scenarios.** Running a saved scenario is `/ironbee-run-scenario <name>` — a separate, gate-orthogonal command that owns the pause → act → resume run loop. If the user writes `scenario:<name>` here, don't try to run it: tell them to use `/ironbee-run-scenario <name>` (or describe what to verify in free text instead).

## Steps

1. **Resolve the mode and scenario**: strip a leading `fix` / `report` token (see **Mode**); then on the remainder — a file path → read it now; inline text → use as-is; empty → none. (A `scenario:<name>` reference is NOT handled here — see the note above.)
2. **Spawn the verifier** via the Agent tool with `subagent_type: "ironbee-verifier"` and a prompt that states the task, the mode, and the scenario, e.g.:
   > Verify the current code changes.
   > Mode: \<`fix` in fix mode — OMIT this line entirely in verify-only mode>
   > \<ONE of: `Scenario: <resolved text>` (free text / file contents) — OR — `Scenario: none — exercise the changed pages/endpoints`>
   The verifier runs `verification-start` (relaying the fix intent to IronBee's completion gate, which then enforces fix-until-pass on you) → drives every active cycle's tools → submits the single verdict, all in this shared session. It resolves the session id from the environment, so you don't pass one.
   **Wait for the verifier's verdict before you report anything.** Claude Code may run the verifier in the background whatever you ask: then say the check is still running, wait for its completion notice, and only then relay the verdict. Never report the change as verified, or end your work on it, before the verdict has arrived.
3. **Relay the verifier's summary** — the verdict status and, on fail, the issues it found.
4. **On a fail verdict, branch by mode**:
   - **Verify-only (default)**: stop here. Report the issues clearly and suggest `/ironbee-verify fix` to repair them. Do not edit code.
   - **Fix mode (`fix` token)**: fix the issues it reported. Optionally record what you fixed so the next pass verdict can describe it:
     ```
     echo '{"fixes":["what you repaired"]}' | ironbee hook record-fix
     ```
     Then re-run the verification by re-delegating (step 2) — repeat until the verdict passes. If the verifier relays `RETRY LIMIT REACHED` (consecutive fail verdicts hit `maxRetries`), stop the loop: report the unresolved issues to the user and end the turn. (If you skip `record-fix`, IronBee fills `fixes` from the files you changed since the fail.)

Do NOT verify inline — always delegate, so your context stays clean. The per-cycle "how to verify" detail (which tools to drive, the verdict expectations) lives in the `ironbee-verifier` sub-agent itself — you don't need it here to delegate.

---

## What the verifier judges (so you know what to expect back)

- It submits a **fail** verdict on ANY problem on any active cycle — wrong data, unexpected errors, broken interactions, missing evidence. It does not rationalize problems away.
- Its `checks` are one entry per check actually performed — what was done and what was observed — in the platform's entry shape (a short **bold title**, one or two sentences, then `Where:` / `Proof:` / `Impact:` lines when they apply), never a generic statement that the change works.

## Important
- The **verifier** produces the verdict; your job is to delegate, relay it, and — in fix mode — fix on fail.
- **Fix mode only**: a fail verdict means you must fix the issues and re-delegate until pass. In verify-only mode (the default) you report and stop — fixing without the `fix` token is overstepping.
- Never verify inline to "save a round trip" — delegation keeps your context clean and is the supported path.
