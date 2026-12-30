# Proposal

[Back to the index](../README.md)

[Proposal.java](../../../backend/src/main/java/com/claudeduet/approval/Proposal.java) · sealed interface (package `approval`)

## 1. Purpose

- Exists to: be the common name of what a run prepared and that still needs a card.
- Solves: an outcome of a run can carry an email or events, but nothing else.

## 2. Responsibilities

1. Allow exactly two kinds: `Draft` and `EventsDraft`.

## 3. Key Methods

| Method | What it does |
|---|---|
| `(none)` | It has no methods; the compiler knows both kinds |

### Example

```java
switch (proposal) {
	case Draft draft -> save(run, draft);
	case EventsDraft draft -> save(run, draft);
}
```

## 4. Dependencies

- Uses: nothing.
- Called by: `Outcome` holds it, `ApprovalService` saves it.
- Collaborates with: `Draft`, `EventsDraft`.

## 5. Position in Workflow

- Called when: a workflow ends with something to approve.
- Gets data from: `ReplyWorkflow`, `NewEmailWorkflow`, `EventWorkflow`, `BriefWorkflow`.
- Gives data to: `ApprovalService`.

## 6. Important Notes

- Business rules: a workflow can only propose. It has no way to send or create.
- Design patterns: sealed type.
- Things to be careful about: a third kind needs a new card, a new check and a new decision record.

## 7. My Understanding

An envelope labelled "please sign", with only two forms that fit in it.
