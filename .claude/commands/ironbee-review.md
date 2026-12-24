---
argument-hint: "[report|fix|price] [low|medium|high|critical] [loop] [rounds:<n>] [exclude:<glob,...>] [fresh]"
description: Run an IronBee code review of the local checkout and relay it. `fix` also fixes the blocking findings once; `fix loop` or `fix rounds:<n>` reviews again after each fix pass, up to a cap; `price` only asks what the review would cost. Runs only when the user invokes it — a review spends the team's credits.
disable-model-invocation: true
---

# IronBee Review

Review the local checkout with `ironbee review` — this branch's unpushed commits and its staged, unstaged and untracked changes, sent as one patch — and relay the result. In `fix` mode you then fix the blocking findings yourself; with a loop you review again after each fix pass. Run every step yourself, in this conversation — no sub-agent.

## Arguments

> Arguments: `$ARGUMENTS`

The first token is the mode when it is `report`, `fix` or `price`; otherwise the mode is `report` and the first token is read with the rest. The remaining tokens come in any order:

| Token | Effect |
|---|---|
| `low` / `medium` / `high` / `critical` | what blocks for this run, in place of the repository's merge gate: passed to every `ironbee review` call of the command, the price's dry run included, as `--gate '<word>'` |
| `loop` | review again after each fix pass, up to the configured cap (fix mode) |
| `rounds:<n>` | the same with a cap of `n` rounds, an integer from 1 to 20; wins over `loop` (fix mode) |
| `exclude:<glob,...>` | keep these paths out of the review, in every round: one `--exclude` per glob (`*` within a folder, `**` across folders, matched from the repository root) |
| `fresh` | `--fresh` on the first round: a first review even when a follow-up of an earlier one is possible |

Outside `fix` mode, `loop` and `rounds:<n>` are ignored — say so in the report. Any other token, a `rounds:` value that is not an integer from 1 to 20 included, stops the command: reply with one line naming the token and the grammar above, and run nothing.

## Rules for every command line

- Every `ironbee review` run passes `--include-unstaged --include-untracked`, so the review reads the working tree as it is.
- Single-quote every `--exclude`, `--addressed` and `--gate` value (`--exclude '<glob>'`, `--addressed '<id>'`, `--gate '<word>'`): the shell would expand an unquoted glob, and a finding id carries a file path the shell could split or expand. Write a single quote inside a value as `'\''`.
- Every round of one command passes the same `--include-*` flags, the same `--exclude` values and the same `--gate`: a follow-up is only possible over the same set of changes, and every round marks its findings by the same gate.
- Never cancel a review: no `ironbee review cancel`. A watch that ends with exit 3 leaves the review running — watch it again.

## Findings and what blocks

The review's JSON lists its findings under `result.findings`, each with an `id`, a `state`, a `severity`, a `path` and a `line`, a `claim`, a `blocking` flag, and on most new findings a suggested `fix`. The states:

- `new` — found in this round; every finding of a first review is `new`;
- `open` — an earlier round's finding still standing at the new code;
- `fixed` — an earlier finding the review read as addressed;
- `dropped` — an earlier finding whose code is gone or changed so that it no longer applies.

`result.gate` is the gate the review marked its findings by: `blockAt` is a severity or `never`, and `source` is `request` when this command's `--gate` set it, `repository` when it is the repository's merge gate. A finding marked `listed` has no inline comment of its own: it is below the repository's comment threshold, on a file the diff shows no line of, or past the comment cap. `listed` says nothing about blocking: a listed finding marked `blocking: true` blocks and is fixed like any other.

A **blocking finding** is one the review marked `blocking: true`, and no other. Never work out from the severities which findings block: a severity word reaches the review as `--gate`, and the review marks every finding by it.

When `result.gate.blockAt` is `never`, nothing blocks: report mode says so; fix mode fixes nothing and says so, adding that a severity word on the command sets what blocks for a run.

## Steps

### 1. Preflight

Run `git status --porcelain` and `git branch --show-current`, then tell the user in one line what the review will send: this branch's unpushed commits and its staged, unstaged and untracked changes, less the `exclude:` globs (the configured `review.exclude` paths, ignored files and `.ironbee/` folders always stay home). When the run prints its pre-send block on stderr, name the paths it says it leaves out.

### 2. Price mode

Run `ironbee review --dry-run --include-unstaged --include-untracked [--exclude '<glob>' ...] [--gate '<word>'] [--fresh] --json` and relay from its JSON: the price in credits, the size class and depth, the read basis when the review would be a follow-up, the credits left, and the paths left out. When the JSON carries `unchangedSince`, say instead that nothing changed since that review and that no review would be created. When the estimate failed (`estimateError`), relay its message. Stop there: price mode never creates a review and never edits.

### 3. The run

1. Create the review:

   `ironbee review --include-unstaged --include-untracked [--exclude '<glob>' ...] [--gate '<word>'] [--fresh] [--previous <id> --addressed '<id>' ...] --no-wait --json`

   `--gate` goes on every round when the command carries a severity word; `--fresh` goes on the first round only; `--previous` and `--addressed` only on a loop's later rounds (step 6). Read the JSON on stdout:
   - `unchangedSince` present: no review was created — the tree is the one that review read, and the printed job is that review. On the first round, report it as that review's result, with nothing spent, and in fix mode work from its findings. On a later round it ends the loop (step 6).
   - otherwise `id` is the new review. Lines on stderr say whether it follows an earlier review or why it does not; relay a fallback to a first review in one line.
   - a non-zero exit with neither: relay the error as the CLI words it and stop.
2. Follow it: run `ironbee review status <id> --watch --max-wait 540 --json` in the foreground, with the Bash tool's `timeout` set to `600000` (its maximum). Exit 3 means the review is still running: run the same command again, as often as it takes. Any other exit code ends the wait — 0 the review succeeded, 1 it failed or could not be read, 2 it was cancelled — and the JSON it printed is the review.

### 4. The report

From the review's JSON:

- first, one status line in a fixed shape, as the check run titles a review: `round <n> · read <first|delta|whole|nothing> · <N> open (critical <a> · high <b> · medium <c> · low <d>) · <N> new · <N> fixed · <N> dropped · <N> listed · gate <blockAt> · <N> blocking · <N> credits` — open counts the `new` and `open` findings, listed the ones among them with no inline comment of their own, blocking the ones marked `blocking: true`; `<blockAt>` is `result.gate.blockAt`; a first review is round 1;
- on a first review, the summary (`result.summary`); on a follow-up, the round line: which review it follows, its round, and what it read (`delta`, `whole` or `nothing`);
- the counts by state;
- what blocks — `result.gate.blockAt` and who set it (its `source`) — then every blocking finding as `path:line · severity · claim`, saying whether a suggested fix came with it; under the gate `never`, say that nothing blocks;
- the `fixed` and the `dropped` findings, each with its sentence (`body`);
- the listed findings that do not block, in one line;
- the credits this review used (the job's `credits`).

Relay a refusal or a failure as the CLI words it: the repository not bound to a project, code review disabled, no installation, the credits run out, a follow-up that fell back to a first review, a failed round with its error type and message. A failed or cancelled review is never reported as a clean one.

Once, at the end of the command (after the last round), run `ironbee credits --json` for the closing report's credits. When its `release` is not null, the team's credits open in steps over the month: say the credits open now (`left`), that `opensNext` more open on `opensAt` (left out when `opensNext` is 0), and that the month resets on `windowEnd`. Otherwise say the credits left this month (`left`; -1 means unlimited) and when they reset (`windowEnd`).

In report mode, end with the closing report (step 7) and stop.

### 5. Fix mode

For every blocking finding, read the code at its location in the current file, then decide:

- fix it as you see fit — a suggested fix is a hint written against the code the review read: check it against the file first, adapt it or write your own, and never apply it verbatim without reading the file;
- or decline it, with a one-line reason.

Edit with your own tools. Fix only blocking findings, `listed` or not, unless the user asked for more; leave `fixed` and `dropped` ones alone. Then report what you fixed (the finding, its location, what changed) and what you declined, with each reason.

Without a loop, this is one pass: no second review. End with the closing report (step 7).

### 6. The loop (`loop` or `rounds:<n>`)

The cap is `n` from `rounds:<n>`. Otherwise run `ironbee config get review.fix.maxRounds` and read its output as an integer from 1 to 20; anything else — no value, an error, a number outside the range, text — means the default, 5. A round is one review and its fix pass; the first review is round 1.

After a round's fix pass, when you fixed at least one finding and fewer rounds than the cap have run, start the next round: step 3 with `--previous <the last review's id>` and one `--addressed '<id>'` for each finding you fixed in that pass (the same `--include-*`, `--exclude` and `--gate` flags, no `--fresh`), then steps 4 and 5.

The loop stops when:

- no blocking finding is left — the clean end, with no fix pass;
- the cap is reached — the last pass's fixes have not been reviewed again; say so;
- a fix pass fixed nothing — every blocking finding was declined;
- the CLI answers `unchangedSince` — the tree is still the one the last review read;
- a round's review did not succeed — its create was refused, or its watch ended with exit 1 or 2. Report the failure with its error type and message; it is never a clean stop.

When the loop stops, end with the closing report (step 7).

### 7. The closing report

Report and fix mode end the reply with the closing report: the six parts below, in this order, each under its own short heading, and nothing after them. A part with nothing in it says "none".

1. **Rounds** — one line per round: the status line of step 4 with the review's id; a single review is one line.
2. **Why it ended** — exactly one reason, the first of these that applies, named plainly:
   - a round did not succeed: its error type and message — never a clean end;
   - the CLI answered `unchangedSince` on a later round: the tree is still the one the last review read;
   - nothing blocking is left: the last review left no blocking finding, so no fix pass followed it; name the gate and who set it — under the gate `never`, say that it blocks nothing and that a severity word on the command sets what blocks for a run;
   - the last pass fixed nothing: every blocking finding was declined;
   - the cap was reached: the cap and where it came from (`rounds:<n>`, the configured `review.fix.maxRounds`, or the default 5 because the configured one was missing or invalid); the last pass's fixes were not reviewed again, and one more round — `/ironbee-review fix rounds:1`, with this run's `exclude:` tokens and severity word — would review them;
   - fix mode without a loop: one pass, no second review; say whether blocking findings remain;
   - report mode: one review and no fix pass; name the gate and say that blocking findings stand under it, so suggest `/ironbee-review fix`.
3. **Still open** — first the gate and who set it, in one line; then every finding the last review left `new` or `open` that you did not fix after it, one line each: severity, `path:line`, the claim in a few words, and whether it blocks (its `blocking` flag, whether or not it is `listed`). Mark each one you declined as declined, with the reason in a few words.
4. **Fixed** — per round, each finding you fixed: severity, `path:line`, and what changed.
5. **Not reviewed again** — the fixes of the last pass when no review followed them.
6. **Credits** — what each round used (the job's `credits`) and the total, and the credits left with when they reset, or with a non-null `release` the credits open now, what opens next with its date, and when the month resets, when `ironbee credits --json` gave them.

## Never

- An edit in report or price mode.
- A fix outside the blocking set, unless the user asked for it.
- A cancelled review, or a review the user did not ask for.
