# Research: Simple lookup

## R1. Who proposes the search values
- **Decision**: a model call with its own prompt and JSON schema. No tool calling of the provider.
- **Rationale**: the tool is already chosen, so only values are missing. It uses the same path as every other prompt:
  schema, rules, one correction, trace, budget.
- **Alternatives considered**: tool calling (the agent of CDL-15 needs it, a single call does not); fixed rules on the
  text of the question (fail with free Vietnamese and English text).

## R2. Checking the values
- **Decision**: the rules use `ToolDefinitions.Definition.check`, `GmailQuery.of` and `CalendarRange.of` before the call.
- **Rationale**: these are the checks that the call makes anyway. A mistake is then corrected once, instead of using up
  the only tool call.
- **Alternatives considered**: a second set of rules (would drift apart).

## R3. The period
- **Decision**: code turns missing ends into fixed times before the call: email the last 7 days, calendar the next 7.
- **Rationale**: "nothing found" must name the period that was really searched.

## R4. Time zone
- **Decision**: `app.time-zone`; empty means the zone of the computer. Times of all entries are converted to it.
- **Rationale**: Gmail gives times in UTC, and models make mistakes when they convert. The app runs on the user's PC.
- **Alternatives considered**: sending the zone from the browser (changes the API and the page for no gain today); the
  zone of the calendar (needs another read).

## R5. How many entries
- **Decision**: 20, the maximum of the tools, unless the user asks for a number ("latest" is 1). When 20 were not enough,
  code adds a sentence.
- **Rationale**: a low default would hide entries. A number that the user chose needs no warning.

## R6. Which model
- **Decision**: the routing model for both prompts (default `upstage/solar-mini-4-5`).
- **Rationale**: 10 of 10 questions right in the comparison of CDL-41, first try every time, about 1.6 s for each call.
  Free models may keep or train on what they receive, so they must not see real email.
- **Alternatives considered**: a third model setting (nothing to choose from yet).

## R7. What the provider keeps
- **Decision**: each `lookup-answer` request sets `provider.zdr` to `true` and `provider.data_collection` to `deny`.
- **Rationale**: OpenRouter then only uses endpoints with zero data retention and refuses otherwise. On 2026-12-25 the
  only endpoint of `upstage/solar-mini-4-5` is `upstage/zdr`. A check for each request still holds when somebody changes
  the model or the provider changes its policy.
- **Limit**: with the account's default settings OpenRouter also accepts "Safety Retention" endpoints, which may keep
  text only against abuse. "ZDR only" in the account's privacy settings excludes them.
- **Sources**: OpenRouter documentation, "Provider Routing" and "Provider logging"; endpoint list of the model.
- **Not covered**: `request-analysis` and `lookup-arguments` get the user's own words, not email text, as before.

## R8. Outcome of a value that stays wrong
- **Decision**: the run ends `FAILED`, `INVALID_ARGUMENTS`, and asks for a period, person or subject.
- **Alternatives considered**: searching with defaults (would answer another question than the one asked).
