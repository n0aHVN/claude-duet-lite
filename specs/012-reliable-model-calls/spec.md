# Feature Specification: Reliable model calls

**Feature Branch**: `012-reliable-model-calls` (spec name; work is on `main`)

**Created**: 2026-12-25

**Status**: Draft

**Input**: User description: "Reliable model calls, ticket CDL-45 in docs/backlog.md. A temporary failure of the model (too many requests, provider unavailable, timeout) no longer ends a run at once. Only temporary failures are tried again: at most 3 extra tries per call, with growing random waits, respecting the wait time that the provider asks for. Every other failure (not configured, rejected, refused, cut off) is reported at once. An invalid answer still gets exactly one correction, which is not a retry. One run has one shared budget: at most 4 extra tries and 140 seconds in total, because the chat page waits 150 seconds; a call starts only if it can end in time. After 5 temporary failures in a row a model is not called for 30 seconds and the user is told at once; then one trial call decides whether it is used again; one model does not block another. Only one place repeats calls. A failed call never moves to another model (ADR 0009). Every try is recorded in the trace with its number. Evaluation programs keep the retries but not the pause, so one bad minute does not lose many cases."

**Tickets**: CDL-45

**Replaces**: the part of FR-006 in [spec 002](../002-prompts-routing/spec.md) that forbade repeating any failed call.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - A short disturbance does not end my request (Priority: P1)

As a user, I want the app to try again when the model is busy for a moment, so that I get my answer without sending the
request again.

**Why this priority**: Today one busy moment of the model ends the run. This is the reason for the ticket.

**Independent Test**: Let a stand-in for the model fail twice with "too many requests" and then answer. The request ends
normally.

**Acceptance Scenarios**:

1. **Given** a model that is busy twice and then answers, **When** I send a request, **Then** it is handled normally.
2. **Given** a model that names a waiting time, **When** the app tries again, **Then** it waits at least that long.
3. **Given** a model that stays unavailable, **When** 3 extra tries have failed, **Then** the run fails with a clear
   message, and no other model was asked.
4. **Given** a failure that waiting cannot fix (no access key, rejected, refused, answer cut off), **When** it happens,
   **Then** it is reported after that one try.
5. **Given** an invalid answer, **When** it is checked, **Then** it gets one correction as before, also after a retry.
6. **Given** a finished run, **When** I look at its trace, **Then** I see every try with its number and result.

---

### User Story 2 - A request never waits without end (Priority: P1)

As a user, I want an answer or a clear failure before the page gives up, so that I am never left without a result.

**Why this priority**: Retries without limits are worse than none: the page would give up while the app keeps calling.

**Independent Test**: Let every try take its full time. The run ends within its time limit.

**Acceptance Scenarios**:

1. **Given** a run with several model calls, **When** tries fail in more than one of them, **Then** the run makes at
   most 4 extra tries in total.
2. **Given** too little time for another try, **When** a call fails, **Then** the app does not start it and reports the
   failure.
3. **Given** a waiting time from the provider that is longer than the time left, **When** a call fails, **Then** the app
   reports the failure at once instead of waiting.

---

### User Story 3 - A model that is down is left alone (Priority: P2)

As a user, I want to be told at once when the model is down, and as the owner, I do not want the app to keep calling it.

**Why this priority**: It saves waiting and calls, but the first two stories already give a correct result.

**Independent Test**: Let a stand-in fail 5 times in a row. The next request is answered without a call; after the pause
one call decides.

**Acceptance Scenarios**:

1. **Given** 5 temporary failures of a model in a row, **When** the next request needs it within 30 seconds, **Then** the
   user is told at once that the model is not available for the moment, and the model is not called.
2. **Given** the 30 seconds are over, **When** the next request comes, **Then** exactly one trial call is made. If it
   works, the model is used normally again; if not, the pause starts again.
3. **Given** one model in its pause, **When** a request needs another model, **Then** that one is called normally.
4. **Given** an evaluation run, **When** the model fails many times, **Then** every case still gets its own tries.

---

### Edge Cases

- The provider answers, but with an error that is not temporary: this ends a series of temporary failures.
- The 5th failure happens during the tries of one call: the pause starts and the remaining tries are not made.
- Two requests come right after the pause: only one makes the trial call, the other is told that the model is paused.
- A trial call ends without telling whether the model works, for example through a program error: the model must not stay
  blocked forever.
- The provider names a waiting time that cannot be read: the normal waiting time is used.
- The app restarts: a pause is forgotten, and the first failures count again.
- An invalid answer comes when there is no time for a correction: it is treated like an answer that stayed invalid.

## Requirements *(mandatory)*

### Functional Requirements

**Trying again**

- **FR-001**: A call that fails for a temporary reason (too many requests, provider unavailable, no answer in time) MUST
  be tried again, at most 3 times.
- **FR-002**: Every other failure MUST be reported after one try.
- **FR-003**: Waits MUST grow with each try, have a random part, and never be shorter than the time the provider asks
  for.
- **FR-004**: The correction of an invalid answer MUST stay limited to one and MUST NOT count as an extra try.
- **FR-005**: Only one part of the app MUST repeat model calls, so that limits do not multiply.
- **FR-006**: A failed call MUST NOT move to another model.

**Limits of a run**

- **FR-007**: All model calls of a run MUST share one limit of 4 extra tries.
- **FR-008**: All model calls of a run MUST share one time limit of 140 seconds. A try MUST start only if it can end
  within it, even when it takes its longest time.
- **FR-009**: When a limit stops the tries, the last failure MUST be reported.

**Pausing a model**

- **FR-010**: After 5 temporary failures in a row, counted for each model separately, the model MUST NOT be called for 30
  seconds. Requests that need it MUST fail at once with their own reason.
- **FR-011**: After the pause exactly one trial call MUST decide whether the model is used normally or paused again.
- **FR-012**: Evaluation programs MUST be able to run without the pause.

**Record**

- **FR-013**: Every try MUST be in the trace with its number, result and duration. A request stopped by the pause MUST be
  recognisable there.
- **FR-014**: Records, logs and messages MUST NOT contain prompts, answers or the access key.
- **FR-015**: The limits, waits and pause MUST be settings with the values above as default.

### Key Entities

- **Try**: one request to a model, with its number within the call, result and duration.
- **Run budget**: the extra tries and the time that one run has left.
- **Model state**: for each model, whether it is used normally, paused, or waiting for the result of a trial call.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A request succeeds in 100% of the tests in which the model fails at most 3 times for a moment and time is
  left.
- **SC-002**: No test shows more than 4 tries for one call or more than 4 extra tries in one run.
- **SC-003**: Every run ends within 140 seconds, which is before the page gives up.
- **SC-004**: While a model is paused, the user gets the answer in under 1 second after the app needs that model.
- **SC-005**: Failures that waiting cannot fix cause exactly one try in 100% of the tests.
- **SC-006**: Every rule has a test that calls no real model.

## Assumptions

- A repeated model call is safe, because a model call changes nothing outside the app. Tool calls keep their own rule
  from [spec 001](../001-connectors-mcp/spec.md), and actions with side effects are never repeated.
- A repeated call can cost money when the provider worked on the failed one. The limit of extra tries bounds this.
- The app has one user and runs as one process, so the state of a model is kept in memory.
- The values follow section 6.1 of the [project brief](../../docs/project-brief.md) and NFR-02.
- Turn, token and cost limits belong to the agent (CDL-15), which extends the same run budget. Alerts belong to CDL-46.
