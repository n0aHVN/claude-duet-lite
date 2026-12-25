# Quickstart: checking this feature

## Automated checks (no key, no real model)
From `backend/`, with Docker running: `.\mvnw.cmd verify`.

They cover the Skill's form, every mistake that must stop the start, the order of the records, refused files and
invalid choices.

## Trigger cases (needs your key)
1. Set `OPENROUTER_API_KEY` and `OPENROUTER_MODEL` as described in the [runbook](../../docs/09-runbook.md).
2. Run the trigger command from the runbook. It makes 20 model calls.
3. Expected in `evaluation/skill-triggers/report.log`: at least 9 of 10 right in each group, and one line per wrong
   choice.
4. If it is lower, change the Skill's description, not the cases.

## Reading the Skill
Read `backend/src/main/resources/skills/morning-brief/SKILL.md` as if you had to write the brief by hand. Every step
should be clear without asking.

Rules: [skill format](contracts/skill-format.md). Records: [data model](data-model.md).
