# Research: Daily Brief Skills

**Date**: 2026-12-24

## R1. Form of a Skill
- **Decision**: a folder with `SKILL.md` (YAML header and text) and `references/`, following the open Agent Skills form.
- **Rationale**: the training program asks for it, and the files stay readable without the app.
- **Alternatives**: a longer prompt (always loaded); a database table (no review in git).

## R2. How the tool list is written
- **Decision**: `metadata.required-tools`, a space-separated list. Not the optional field `allowed-tools`.
- **Rationale**: some clients read `allowed-tools` as approval. Here a Skill must never grant a permission.
- **Alternatives**: a list in the text only (cannot be checked at the start).

## R3. Checking at the start
- **Decision**: read every folder when the app starts. A wrong name, missing description, unknown tool, linked
  file that does not exist, or a main text of 500 lines or more stops the start.
- **Rationale**: the files are part of the app, so a mistake is a programming error and must not wait for a user.
- **Alternatives**: skipping a broken Skill (the brief would silently lose its procedure).

## R4. Who chooses the Skill
- **Decision**: a registered workflow names its Skill. Without a workflow, the model gets names and descriptions
  and returns one name or `none`. Code checks the name against the found Skills.
- **Rationale**: the daily brief is known, so a model call would add only cost and risk. The description still has
  to work for the agent path and for two Skills (CDL-33).
- **Alternatives**: always the model; adding a field to the request description of spec 002 (mixes two purposes and
  changes a finished contract).

## R5. Skill names in the answer's schema
- **Decision**: free text in the schema, checked in code. Unlike workflows, names are not listed in the schema.
- **Rationale**: Skills are found, not registered in code; a new folder must not need a new prompt version.

## R6. Reading extra files
- **Decision**: the list of files is fixed when the app starts. A name that is not on the list is refused, so no
  path is ever built from a model answer.
- **Rationale**: this rules out leaving the folder.

## R7. Records
- **Decision**: one `span` of type `SKILL` per step, with outcome `DISCOVERED`, `SELECTED`, `LOADED`,
  `RESOURCE_READ` or `REFUSED`.
- **Rationale**: the span has run, time and order; the names are those of the training program.
- **Alternatives**: a new table.

## R8. Trigger cases
- **Decision**: 20 made-up requests in one file with the expected Skill. A small program runs them through the real
  choice, prints each wrong one, precision and recall, and saves a log, like the prompt samples.
- **Rationale**: only a real model shows whether the description works. Tests use a fake model.

---

# Extension (CDL-53, 16, 33, 18, 19)

## R9. Where kept email is used
- **Decision**: inside `GmailConnector`. A search asks Gmail for the matching IDs, takes known emails from the table and loads only
  the details of the others. If known emails are among them, one more list request with "unread" tells which are unread now, because
  this changes. Opening a kept email first asks Gmail for its labels only (`format=minimal`).
- **Rationale**: tools, policy and agent stay as they are. 20 known emails need 2 requests instead of 21.
- **Alternatives**: a table used by the workflow only, so that questions would read again; loading full texts during a search, which
  keeps more private text than was ever needed.

## R10. When a row is written and deleted
- **Decision**: rows are written after `GoogleCalls` has confirmed that the connection is still the same. A row is deleted when Gmail
  says "not found" or shows the label spam or trash, and all rows of the user when Google is disconnected. A row that cannot be
  decrypted counts as unknown and is written again.
- **Alternatives**: writing during the read, which could leave a row behind after a disconnect.

## R11. The stages
- **Decision**: one class `BriefWorkflow` with five methods in a fixed order. Each stage writes one `span` of type `STAGE`.

| Stage | Who | Check |
|---|---|---|
| `read` | code: search and event list at the same time | at least one source answered |
| `facts` | code: order, clashes, meetings that are over, which emails need ranking; opens those and the known high and normal ones | every item has an ID of this run |
| `rank` | model, one call for all unranked emails; skipped when there are none | each email exactly once, quote occurs in its text |
| `write` | model, one call | only known labels, all shown emails present, at most five actions, none about a meeting that is over |
| `check` | code: builds the text and the source list | every line has a source; decides the end status |

- **Rationale**: the training program wants stage contracts; methods with typed results are the smallest form.
- **Alternatives**: a general pipeline engine, too much for two workflows; one call for ranking and writing, which could not reuse a
  kept ranking.

## R12. What the model gets of an email
- **Decision**: sender, subject, time and the first 1,500 characters of the text, as JSON with labels `E1`, `E2` and meetings as `M1`.
  If an email cannot be opened now, its preview is used, and no passage is saved for it.
- **Rationale**: the reason for an email is nearly always at its beginning; 20 full texts would exceed the token limit.

## R13. Who writes what in the brief
- **Decision**: code writes times, titles, order, clash and "over" marks, counts, missing sources and source numbers. The model writes
  the sentence about the day, one line for each high or normal email, notes on meetings and the next actions, as JSON. It also returns
  the language, `en` or `vi`, and code has the headings in both; another language gets English headings.
- **Rationale**: a wrong time is the worst error of a brief, so the model never writes one that code knows.

## R14. Model
- **Decision**: `email_ranking` and `brief_writing` use the agent model. No new setting.
- **Rationale**: it is allowed for private content and cheap enough for 20 emails.
- **Note**: the older prompt `email-analysis` stays for the evaluation of prompts only. The app ranks with `email-ranking`.

## R15. "Which emails are urgent?"
- **Decision**: a second registered workflow `urgent-emails`, the same class with a flag: no calendar, and only the emails are shown. The
  request analysis needs version 4, because its schema lists the workflow names.
- **Alternatives**: always return the whole brief; the owner chose a list of emails.

## R16. Version of the rubric
- **Decision**: a kept ranking is valid while the hash of rubric, ranking prompt and date of the user is the same, because what is
  due today is not due today tomorrow; `email.rubric_version` holds its first
  12 characters.
- **Alternatives**: a number by hand, which is easily forgotten.

## R17. Quotes and passages
- **Decision**: the model returns `quotes` (label and copied words) before the answer. Code finds the words in the text with white space
  ignored and saves start and length. Every opened email that the answer names needs at least one quote that was found; otherwise the
  answer goes back once and then ends as `INSUFFICIENT_EVIDENCE`. Simple lookups see only previews and need none.
- **Rationale**: positions given by a model are wrong too often; copied words can be checked.
- **Limit**: code proves that the words exist, not that they mean what the answer says.

## R18. Opening a source
- **Decision**: `GET /api/runs/{id}/evidence/{position}`. Code checks the owner of the run, then reads the email with the same tool, so it
  is authorized and recorded, although the run has ended. The page shows the passages as plain text.
- **Alternatives**: the source ID in the address, which contains a colon and an ID of Google; sending passages with every answer, which
  reads Gmail for sources that nobody opens.

## R19. How the agent follows a Skill
- **Decision**: before its first step, the model chooses a Skill from names and descriptions (R4). Code adds the main text and the extra
  files that it links to as `procedure`. If the choice fails, the agent works without a Skill and the record says so.
- **Rationale**: a Skill helps, but a question can be answered without it.
- **Alternatives**: a tool that loads Skills, which gives the model one more thing to do wrong.

## R20. Release of a Skill
- **Decision**: owner, version, scope and needed tools are in the front matter; each Skill has a `CHANGELOG.md`, which the program does not
  load. Old descriptions stay with their results in `evaluation/skill-triggers/`. The release is a pull request of the project.
