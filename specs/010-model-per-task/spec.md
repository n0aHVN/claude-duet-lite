# Feature Specification: A model for each kind of work

**Feature Branch**: `010-model-per-task` (spec name; work is on `main`)

**Created**: 2026-12-24

**Status**: Draft

**Input**: User description: "A model for each kind of work, ticket CDL-41 in docs/backlog.md. Today every model call uses one model. The owner wants: choosing the route and the Skill with upstage/solar-mini-4-5 (cheap, paid), reading an email with its own model that may be set later and is empty for now, everything else with the default free model. Models are chosen by configuration only, never by a model answer or a request. A failed call is reported and never moves to another model by itself (owner chose this over automatic fallback). Every call record names the model. The evaluation set must be able to keep results of different model setups next to each other, and is run with Solar and compared with the free baseline."

**Tickets**: CDL-41

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Choose the model for each kind of work (Priority: P1)

As the owner, I want routing to use a stronger model than the rest, and later give reading email its own model, so that
I pay only where a better answer matters.

**Why this priority**: This is the change the owner asked for. The other story measures it.

**Independent Test**: Give each kind of work a different model name, run one call of each kind, and look at which model
was asked.

**Acceptance Scenarios**:

1. **Given** a model for routing, **When** the app chooses a route or a Skill, **Then** it asks that model.
2. **Given** no model for reading email, **When** the app reads an email, **Then** it asks the default model.
3. **Given** a model for reading email, **When** the app reads an email, **Then** it asks that model, and routing is
   unchanged.
4. **Given** a kind of work without its own setting, **When** it calls a model, **Then** it asks the default model.
5. **Given** a finished call, **When** I look at its record, **Then** I see which model was used.
6. **Given** a call that fails, **When** the app reports it, **Then** no other model was asked and the record names the
   model that failed.

---

### User Story 2 - Compare two model setups (Priority: P2)

As the owner, I want the results of two model setups next to each other on the same cases, so that I decide with
numbers whether the paid model is worth it.

**Why this priority**: It needs User Story 1 and turns the choice into evidence.

**Independent Test**: Run the evaluation set under two names with prepared answers. Both reports exist and the first
is unchanged.

**Acceptance Scenarios**:

1. **Given** a finished baseline, **When** I run the set under another name, **Then** a second report appears and the
   baseline stays as it was.
2. **Given** a setup with different models for different tasks, **When** I read its report, **Then** I see the model of
   each task.
3. **Given** answers of two models for the same task in one report, **When** I read it, **Then** it warns me not to
   compare the numbers.

### Edge Cases

- A setting holds only spaces: it counts as not set.
- No default model and no model for this kind of work: the call fails with a message that names the setting, and nothing
  is sent.
- A model name does not exist or does not support checked answers: the call fails with that cause.
- The paid account has no credit: the call fails with that cause. Kinds of work on the free model go on working.
- The answer has to be corrected once: the correction goes to the same model.
- A run name with a path or unusual characters: refused before the first call.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: There MUST be a default model, and an optional own model for (a) routing, which is choosing the route and the
  Skill, and (b) reading an email.
- **FR-002**: A kind of work without its own model MUST use the default model.
- **FR-003**: Only configuration MUST choose the model. A request, an email or a model answer MUST NOT change it.
- **FR-004**: The starting configuration MUST use `upstage/solar-mini-4-5` for routing, the free default model for the
  rest, and no own model for reading email.
- **FR-005**: Each call record MUST name the model used, also when the call failed.
- **FR-006**: A failed call MUST NOT be sent to another model automatically.
- **FR-007**: A correction MUST go to the model that gave the invalid answer.
- **FR-008**: Without a usable model name the call MUST fail before anything is sent, with a message that names the setting.
- **FR-009**: The evaluation MUST be able to save answers and report under a name, without changing those of other names.
- **FR-010**: The evaluation report MUST show the models per task and warn only if one task was answered by more than one model.
- **FR-011**: The evaluation set MUST be run with `upstage/solar-mini-4-5` for all three tasks and compared with the free
  baseline: accuracy, abstention rate, tokens and cost.

### Key Entities

- **Kind of work**: a group of prompts that share a model: routing, reading an email, everything else.
- **Model setup**: which model each kind of work uses.
- **Evaluation run**: the answers and the report of one model setup, with a name.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: In tests with different models, 100% of calls reach the model of their kind of work.
- **SC-002**: Changing a model needs one changed setting and a restart, no code.
- **SC-003**: In tests, a failed call causes exactly one request.
- **SC-004**: Grading the saved free baseline again gives the same numbers as before this change.
- **SC-005**: Two reports on the same 31 cases exist, one per model, and their numbers stand in one table.

## Assumptions

- One access key serves all models, because all are reached through the same service.
- The owner puts credit on the account. The comparison costs less than 0.05 USD; the owner approved it on 24/12.
- Prices and limits are looked up, not enforced here. A daily cost cap is CDL-35.
- Changing prompts to fit a model is out of scope (CDL-34). The same prompt versions are used for both models.
- Later kinds of work, such as writing the brief, start on the default model and may get their own setting then.
- One run per model is a first impression, not proof. Repeated runs are CDL-34.
