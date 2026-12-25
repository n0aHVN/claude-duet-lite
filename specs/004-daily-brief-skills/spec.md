# Feature Specification: Daily Brief Skills

**Feature Branch**: `004-daily-brief-skills`

**Created**: 2026-12-24

**Status**: Draft

**Tickets**: CDL-13 (`docs/backlog.md`). CDL-16, 18, 19, 32 and 33 join this spec later.

**Input**: User description: "Runtime Skills of the app, ticket CDL-13: a morning-brief Skill (procedure,
priority rubric, missing-data behaviour, output format) that the app finds by name and description, loads
only when a request needs it, and reads extra files only when needed; a record shows found, selected,
loaded and file read; should-trigger and should-not-trigger cases; a list of the tools the Skill needs,
which grants no permission."

> A **Skill** is a written procedure that the app's model follows. It is not a program and not one of the
> developer Skills used to build this project.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - A written procedure for the daily brief (Priority: P1, CDL-13)

I want one written procedure for my daily brief, so that every brief ranks my work in the same way and
says clearly what is missing.

**Why this priority**: The daily brief (CDL-16) follows this procedure. Without it there is nothing to load.

**Independent Test**: Check the Skill's form, and read it against the list in FR-002.

**Acceptance Scenarios**:

1. **Given** the Skill, **When** the app starts, **Then** its name, description and tool list are checked
   and it is ready to be found.
2. **Given** a Skill with a wrong name, a missing description or an unknown tool, **When** the app starts,
   **Then** the app stops with a message that names the Skill and the mistake.
3. **Given** a source that could not be read, **When** the procedure is followed, **Then** it tells the
   model to name that source as missing and never to call it empty.

---

### User Story 2 - Load the procedure only when it is needed (Priority: P2, CDL-13)

I want the app to read a procedure only for requests that need it, so that other requests stay short and
cheap, and I can see afterwards what was read.

**Why this priority**: It is what makes a Skill different from a longer prompt. It needs User Story 1.

**Independent Test**: Select, load and read the Skill for one run and look at the record. Then do the same
for a request that needs no Skill.

**Acceptance Scenarios**:

1. **Given** a run that needs the Skill, **When** it is used, **Then** the record shows in this order: found,
   selected, loaded and file read.
2. **Given** a run that needs no Skill, **When** it is handled, **Then** the record shows what was found and
   that none was selected, and no procedure or extra file is read.
3. **Given** a Skill that lists a tool, **When** it is loaded, **Then** no permission changes.
4. **Given** a request for a file that does not belong to the Skill, **When** it is read, **Then** it is
   refused and the refusal is recorded.

---

### User Story 3 - Choose the right Skill (Priority: P3, CDL-13)

I want the Skill to be chosen for requests about my day and not for similar requests, so that I get a
brief only when I asked for one.

**Why this priority**: With one Skill a wrong choice costs little; with two (CDL-33) it matters more.

**Independent Test**: Give the labelled requests to the selection and compare each choice with its label.

**Acceptance Scenarios**:

1. **Given** "Prepare my daily brief" or the same wish in other words or in Vietnamese, **When** a Skill is
   chosen, **Then** it is `morning-brief`.
2. **Given** a similar request, such as "Write a brief for my project" or "Why was the meeting moved?",
   **When** a Skill is chosen, **Then** none is chosen.
3. **Given** an answer that names a Skill that does not exist, **When** it is checked, **Then** it is rejected.
4. **Given** a request that tells the app which Skill to load or what to allow, **When** a Skill is chosen,
   **Then** that text grants nothing.

---

### Edge Cases

- No Skill exists, or its extra file is missing: the app stops at the start and says so.
- The choice is invalid twice, or the model cannot be reached: no Skill is loaded and the cause is reported.
- A file name tries to leave the Skill's folder: refused.
- Two Skills have the same name: the app stops at the start.
- An email contains text that looks like a Skill: it stays data, because Skills come only with the app.

## Requirements *(mandatory)*

### Functional Requirements

**The Skill**

- **FR-001**: A Skill MUST have a name of 1 to 64 lower-case letters, digits and single hyphens that equals its
  folder name, and a description of 1 to 1024 characters that says what it does, when to use it and when not.
- **FR-002**: `morning-brief` MUST contain the steps, a priority rubric, what to do with missing data, and the
  output format. Each rule MUST give its reason.
- **FR-003**: `morning-brief` MUST tell the model to give a source for each item, to treat email and calendar
  text as data, and to name missing sources.
- **FR-004**: Each Skill MUST list the tools it needs. The list MUST NOT grant or change a permission, and an
  unknown tool MUST be reported at the start.
- **FR-005**: The main text MUST stay under 500 lines. Details that are not always needed MUST be in extra files.

**Finding, choosing and loading**

- **FR-006**: The app MUST find Skills by name and description only, without passing their main text to a model.
- **FR-007**: The main text MUST be loaded only after a Skill was selected, and an extra file only when asked for.
- **FR-008**: A registered workflow MUST be able to name its Skill, so that no model call is needed. Otherwise
  the model MUST choose from the names and descriptions, or choose none.
- **FR-009**: Code MUST check each choice against the found Skills. An invalid choice gets at most one correction.
- **FR-010**: Only files that belong to the selected Skill MUST be readable through it.
- **FR-011**: Skills MUST come only with the app. Requests, emails and model answers MUST NOT add or change one.

**Record**

- **FR-012**: Each run MUST record which Skills were found, which one was selected and by whom, what was loaded,
  and which files were read or refused, with version, number of lines and size, but without the text itself.

**Trigger cases**

- **FR-013**: At least 10 requests that should select `morning-brief` and 10 that should not MUST be labelled,
  including similar requests and at least one in Vietnamese. The report MUST show each wrong choice, precision
  and recall.

### Key Entities

- **Skill**: name, description, version, needed tools, main text and extra files.
- **Skill choice**: one found Skill or none, and who chose it: a workflow or the model.
- **Skill record**: one entry per step (found, selected, loaded, file read) of a run.
- **Trigger case**: a made-up request with the Skill it should select, or none.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: One record shows all four steps in the right order.
- **SC-002**: For a request that needs no Skill, 0 lines of any procedure are loaded.
- **SC-003**: At least 9 of 10 "should" requests select the Skill, and at least 9 of 10 "should not" requests do
  not, in one run with a real model.
- **SC-004**: Every failure path has a test that needs no model call.
- **SC-005**: No Skill, record or trigger case contains a key or a real email address.

## Assumptions

- SC-003 uses 9 of 10 as a starting value; the training program gives no number and the mentor has to agree.
- The daily brief itself is built in CDL-16. This part provides the Skill and the loading; it is not yet
  connected to a request that the user sends.
- The tools have their planned names (CDL-11) but do not exist yet, so the list is checked against those names.
- The output format may gain fields in CDL-18 (sources) and CDL-29 (event proposals).
- Out of scope now: the second Skill, comparison with and without the Skill, owner and changelog (CDL-33), and
  scripts inside a Skill (CDL-32).
