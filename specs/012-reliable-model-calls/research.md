# Research: Reliable model calls

## R1. Own loop or a library

- **Decision**: a small loop and a breaker of our own.
- **Rationale**: the rules need a budget shared by a whole run, a check that a try can end in time, and a record of each
  try. The project builds its own harness to learn these parts (ADR 0004), and `GoogleCalls` already has such a loop.
- **Alternatives considered**: Resilience4j (a new dependency, no budget across calls, support for Spring Boot 4 to be
  checked); the retry support of Spring (no budget across calls).

## R2. Where to repeat

- **Decision**: only in `CheckedCall`. `ModelClient.complete` keeps its promise of one attempt.
- **Rationale**: two loops on top of each other multiply: 4 tries in each of two loops are 16 calls.
- **Alternatives considered**: in the client (cannot record a try or see the budget); in `RunService` (would also repeat
  the calls that worked).

## R3. Which failures are temporary

- **Decision**: `RATE_LIMITED` (429) and `UNAVAILABLE` (5xx, 408, timeout, no connection, empty response).
- **Rationale**: waiting can fix these. Today 408 is counted as rejected although it means a timeout, so it moves.
- **Alternatives considered**: also repeating cut-off answers. The same limit would cut them off again.

## R4. How long to wait

- **Decision**: 1 s, 2 s, 4 s, each plus a random part of up to half. When the provider sends `Retry-After`, the longer of
  both. When the wait and one full attempt do not fit into the time left, the call fails at once.
- **Rationale**: the random part keeps parallel evaluation calls from returning together.
- **Alternatives considered**: shortening the wait of the provider. The next try would fail again.

## R5. The time limit

- **Decision**: a deadline of 140 s from the start of the run. A try starts only if the longest attempt, 65 s, still fits.
  The first call of a step without enough time fails with the reason `OUT_OF_TIME`; a correction without enough time is
  left out, and the answer stays invalid.
- **Rationale**: the page waits 150 s and 10 s are left for saving. Stopping a running HTTP call is not needed then.
- **Alternatives considered**: shortening the timeout of the last try. It gives one more try, but with little chance.

## R6. When a model is paused

- **Decision**: each model has its own state in memory: normal, paused, trial. 5 temporary failures in a row start a pause
  of 30 s. After it one call is let through. Any answer of the provider that is not a temporary failure, also a rejected
  request, shows that it can be reached and ends the series.
- **Rationale**: one user and one process need no shared state. The settings can switch it off with the value 0.
- **Alternatives considered**: a failure rate over a time window. With a few calls an hour it says little.

## R7. Evaluation programs

- **Decision**: they keep the retries, with a budget for each case, and set the pause to 0.
- **Rationale**: many cases run in parallel, and a pause would turn many of them into "not measured". Failed tries are not
  answers, so the saved answers and the first-answer rate mean the same as before.
