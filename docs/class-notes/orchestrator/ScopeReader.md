# ScopeReader

[Back to the index](../README.md)

[ScopeReader.java](../../../backend/src/main/java/com/claudeduet/orchestrator/ScopeReader.java) · `@Component` (package `orchestrator`)

## 1. Purpose

- Exists to: let the model read topic, days and language out of the request.
- Solves: code cannot understand "since last Monday", and the model must not write the task of a worker.

## 2. Responsibilities

1. Ask the model with the prompt `review-scope`.
2. Let `ReviewScope` check the answer, with one correction.
3. Return nothing when both answers were invalid, instead of guessing.

## 3. Key Methods

| Method | What it does |
|---|---|
| `read()` | The scope of a review, or empty |

### Example

```text
request: "Go through my emails about Alpha since 20/12, separately my calendar, and compare"
answer:  {"language":"en","topic":"Alpha","emails_from":"2026-12-20","emails_to":"2026-12-29","events_from":"none","events_to":"none"}
```

## 4. Dependencies

- Uses: `CheckedCall`, `PromptTemplate` (`review-scope/v1`), `ReviewScope`.
- Called by: `ReviewOrchestrator`.
- Collaborates with: `OpenRouterClient`, which uses the routing model for it.

## 5. Position in Workflow

- Called when: the first step of a review.
- Gets data from: the request and the messages before it.
- Gives data to: `ReviewScope`.

## 6. Important Notes

- Business rules: only a topic of one to three words gets into a brief, never a sentence of the request.
- Design patterns: structured output with a validator.
- Things to be careful about: twice invalid ends the review as `STAGE_FAILED`. "No topic" would answer another question.

## 7. My Understanding

It listens to the user and fills in the order form. It does not decide who does the work.
