# Backoff

[Back to the index](../README.md)

[Backoff.java](../../../backend/src/main/java/com/claudeduet/common/Backoff.java) · `record` (package `common`)

## 1. Purpose

- Exists to: say how long to wait before the next try.
- Solves: Google reads and model calls need the same waiting rules, so they are written once.

## 2. Responsibilities

1. Double the wait after each failed try.
2. Add a random part, so that several callers do not come back at the same moment.
3. Read the waiting time that a server asks for (`Retry-After`).

## 3. Key Methods

| Method | What it does |
|---|---|
| `delay()` | The wait after a number of retries, with the random part |
| `retryAfter()` | Turns the text of the header into a duration; `null` when it is missing or unreadable |

### Example

With a first wait of 1 second:

| Call | Result |
|---|---|
| `delay(0)` | 1.0 to 1.5 s |
| `delay(1)` | 2.0 to 3.0 s |
| `delay(2)` | 4.0 to 6.0 s |
| `retryAfter("20")` | 20 s |
| `retryAfter("soon")` | `null` |

## 4. Dependencies

- Uses: only the Java library.
- Called by: `GoogleCalls`, `RunBudget`, `OpenRouterClient`.
- Collaborates with: nothing else.

## 5. Position in Workflow

- Called when: a call to Google or to the model failed for a temporary reason.
- Gets data from: the first wait in the settings, and the header of the failed answer.
- Gives data to: the class that decides whether to try again.

## 6. Important Notes

- Business rules: with a first wait of 1 second the waits are 1, 2 and 4 seconds, plus at most half of each.
- Design patterns: value object.
- Things to be careful about: it only calculates. It never waits, and it does not know how many tries are allowed.

## 7. My Understanding

This is a small calculator for patience. The more often something failed, the longer it says to wait, and a server may ask for more.
