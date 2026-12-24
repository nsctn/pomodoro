---
argument-hint: "<what to find: name / description / metadata, e.g. covered path>"
description: Find reusable IronBee verification scenarios by name, description, or metadata. Delegates to the ironbee-scenario sub-agent, which searches the scenario store (fuzzy over name+description, or precise metadata match) and returns the matches.
disable-model-invocation: true
---

# IronBee — Search scenarios

Find saved verification **scenarios** by **delegating to the `ironbee-scenario` sub-agent**.
**You do not run the scenario tools yourself.**

> Query: `$ARGUMENTS`

## Steps
1. **Spawn** the Agent tool with `subagent_type: "ironbee-scenario"` and a prompt:
   > Operation: search
   > Query: \<the user's description — a name/topic for fuzzy search, or a path/tag for metadata match>
   The sub-agent picks the right surface (fuzzy name+description vs precise `metadataMatch`)
   and searches **the scenario store** (one compose store across all platforms).
   **Wait for the sub-agent's report before you answer.** Claude Code may run it in the background whatever you ask: then say it is still running and relay its report once it arrives.
2. **Relay** the matches — name, description, platform, and (for fuzzy search) relevance score.

This is read-only — it changes nothing.
