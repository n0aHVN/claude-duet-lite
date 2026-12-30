# BriefWorkflow

[Back to the index](../README.md)

[BriefWorkflow.java](../../../backend/src/main/java/com/claudeduet/workflows/BriefWorkflow.java) · `@Component`

## 1. Purpose

- Exists to: prepare the daily brief in five fixed stages.
- Solves: the task is the same every morning, so a fixed order is cheaper and safer than an agent that decides each step.

## 2. Responsibilities

1. Read email and calendar at the same time.
2. Run the stages facts, rank, write and check in order, and stop at the first one that fails.
3. Record each stage without content.
4. Decide with `CompletionCheck` how the run ends.
5. For the daily brief only: look for meetings in the opened emails and add a card with events below the text.

## 3. Key Methods

| Method | What it does |
|---|---|
| `run()` | The whole brief as an `Outcome`; throws only when a limit of the run is reached |

### Example

```text
"Prepare my daily brief"
read   12 emails, 3 meetings
facts  8 emails already ranked today; opens 4 new ones and those that are shown
rank   the model ranks 4 emails
write  the model writes the sentences
check  6 sources → COMPLETED

If rank fails: FAILED, STAGE_FAILED, "one step failed: ranking the emails". Nothing after it runs.
```

## 4. Dependencies

- Uses: `MeetingReader`, `MeetingProposals`, `EventText`, `EmailRanker`, `BriefWriter`, `BriefFacts`, `BriefText`, `ToolExecutor`, `SkillService`, `KeptEmails`, `AuditTrail`.
- Called by: `RunService` for the pattern `WORKFLOW`.
- Collaborates with: `WorkflowRegistry`, which says which Skill belongs to it.

## 5. Position in Workflow

- Called when: the router chose a registered workflow.
- Gets data from: Gmail and Google Calendar through the tools, and the Skill `morning-brief`.
- Gives data to: `RunService`, which saves reply and evidence.

## 6. Important Notes

- Business rules: one missing source gives `PARTIAL`, two give `FAILED`. A ranking counts for one day, because "due today" changes overnight.
- Design patterns: pipeline with a check after each stage.
- Things to be careful about: it only reads; a problem with the events adds one line and never changes the brief. An email that a later brief does not open again is not searched for a meeting. Without a new email the stage `rank` is `SKIPPED`.

## 7. My Understanding

It is a recipe: always the same steps in the same order, and if one goes wrong, I stop instead of serving it.
