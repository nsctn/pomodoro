---
argument-hint: "[step] [refresh:<stepId,…>] <name | description> [args:{...}]"
description: Run a saved verification scenario end-to-end. Delegates to the ironbee-scenario sub-agent (operation run) — it drives the pause → act → resume loop, realizes any `llm-action` steps with the platform tools, caches the realization, and reports the outcome. NOT a verification cycle — it submits no verdict and does not gate completion.
disable-model-invocation: true
---

# IronBee — Run scenario

Run a saved verification **scenario** by **delegating to the `ironbee-scenario` sub-agent**
(operation `run`). **You do not run the scenario tools yourself** — the sub-agent owns them, and
the run's tool output (snapshots, screenshots, HTTP bodies) stays in its context, not yours.

> Argument: `$ARGUMENTS`

## Resolve the arguments

Peel these off the front of the argument string, in any order, then the remainder is the scenario:

- **`step`** → step-by-step mode: pause after EVERY step, not just `llm-action` ones. Useful for
  walking a flow / debugging it.
- **`refresh:<stepId>[,<stepId>…]`** → re-resolve those `llm-action` steps from scratch, ignoring
  their cached realizations. **`refresh:all`** → every cached `llm-action` in the scenario.
  (`ironbee scenario status --verbose` lists the step names and which of them are stale.)
- The **remainder is the scenario reference** — an exact name OR a semantic description — **up to
  an optional ` args:` boundary**. A ` args:` token (a space, then `args:`) splits it: text BEFORE
  is the reference, text AFTER is a JSON object of **override arguments** for the scenario's
  `params` (e.g. `checkout args:{ "baseUrl": "https://staging" }`). With no ` args:`, the whole
  remainder is the reference and the scenario runs with its **captured default params**.


> **Step mode + delegation — set expectations.** The sub-agent prints a progress block after every
> pause, but a delegated sub-agent's turn-by-turn output does NOT stream into this conversation —
> you only get its report when it returns. So `step` here gives you a controlled, pause-per-step run
> and a full step-by-step account at the END, not a live blow-by-blow. Say that up front when the
> user asks for step mode, so they aren't waiting on output that won't arrive mid-run.

## Steps

1. **Resolve** the tokens above.
2. **Spawn** the Agent tool with `subagent_type: "ironbee-scenario"` and a prompt:
   > Operation: run
   > Target: \<the name / description>
   > Args: \<the override JSON — OMIT this line when no ` args:` tail was given>
   > Mode: \<include `Mode: step` ONLY when the request began with a `step` token>
   > Refresh: \<`all`, or the comma-separated step names — OMIT when no `refresh:` token was given>
   The sub-agent resolves the reference, starts the run, and drives the **pause → act → resume**
   loop: when the run pauses on an `llm-action` it performs the intent with the platform tools,
   writes the deterministic replay back as that step's cache (stamped with the current commit +
   the paths it covers), and resumes. Cached steps replay without pausing at all.
   **Wait for the sub-agent's report before you answer.** Claude Code may run it in the background whatever you ask: then say it is still running and relay its report once it arrives.
3. **Relay** the sub-agent's report as it returns it. If it hands back a ready-made progress /
   result block, print that **verbatim**.

## Reading the result

- A run is **green only when the verdict is `pass`**. A **`soft-fail`** (soft assertions failed
  while the run continued) is NOT green — say so plainly.
- On a failure, report the failing step and its error rather than a bare "it failed".
- If the sub-agent reports a genuine app DEFECT (the flow legitimately can't succeed), that is the
  headline — the scenario did its job. Do not ask it to weaken the scenario to make the run pass.

## Important

- **This is NOT a verification cycle**: it opens no cycle, submits no verdict, and does not satisfy
  the completion gate. To verify your code changes, use `/ironbee-verify`.
- To **author / change** a scenario use `/ironbee-manage-scenario`; to **find** one,
  `/ironbee-search-scenario`; to **re-validate + repair** stale ones, `/ironbee-sync-scenario`. To
  see which scenarios (and which individual cached steps) went stale without running anything, run
  `ironbee scenario status --verbose`.
