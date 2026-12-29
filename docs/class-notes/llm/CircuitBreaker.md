# CircuitBreaker

[Back to the index](../README.md)

[CircuitBreaker.java](../../../backend/src/main/java/com/claudeduet/llm/CircuitBreaker.java) · class (package `llm`)

## 1. Purpose

- Exists to: leave a model alone for a while when it keeps failing.
- Solves: without it every user request waits through all tries, although the model is clearly down.

## 2. Responsibilities

1. Count temporary failures in a row.
2. Refuse calls during the pause.
3. After the pause let exactly one call through and decide by its result.

## 3. Key Methods

| Method | What it does |
|---|---|
| `allowsCall()` | Whether the model may be called now; also starts the trial |
| `worked()` | The model answered: back to normal |
| `failed()` | One more temporary failure: may start the pause |

### Example

With `app.llm.pause-after=5` and `app.llm.pause=30s`:

```text
5 temporary failures in a row → paused
allowsCall()                  → false
30 seconds later:
allowsCall()                  → true    the one trial call
allowsCall()                  → false   another call has to wait for the trial
worked()                      → used normally again
```

## 4. Dependencies

- Uses: a clock.
- Called by: `OpenRouterClient`, which keeps one breaker for each model.
- Collaborates with: `ModelException` (`CIRCUIT_OPEN`).

## 5. Position in Workflow

- Called when: before and after every request to the model.
- Gets data from: `OpenRouterClient`.
- Gives data to: `OpenRouterClient`, which reports `CIRCUIT_OPEN` instead of calling.

## 6. Important Notes

- Business rules: 5 failures in a row start a pause of 30 seconds. A rejected request or a refused answer is no failure here, because the model could be reached.
- Design patterns: circuit breaker with the states closed, open and half-open.
- Things to be careful about: after `allowsCall()` returned true, `worked()` or `failed()` must always follow, or the trial never ends. The state is in memory and is lost when the app restarts.

## 7. My Understanding

This works like the fuse at home. After too many faults it cuts the line, later it tries once, and it only stays on if that works.
