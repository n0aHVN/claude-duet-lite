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
