# Approval

[Back to the index](../README.md)

[Approval.java](../../../backend/src/main/java/com/claudeduet/persistence/Approval.java) · `@Entity` (package `persistence`)

## 1. Purpose

- Exists to: store one approval and its state.
- Solves: a decision must survive a restart and be made once.

## 2. Responsibilities

1. Hold run, user, action, fingerprint, state and times.
2. For a card with events, remember whether it stands below a brief, and whether that brief missed a source.
3. Remember which card a corrected card replaces.

## 3. Key Methods

| Method | What it does |
|---|---|
| `getState()` | `WAITING`, `SENDING` or one of seven ends |
| `getReplacesId()` | The card that this one corrects, or null |

### Example

```text
run 6f1c…  action SEND_REPLY  state WAITING  created 15:05  expires 15:20  decided –
```

## 4. Dependencies

- Uses: JPA.
- Called by: `ApprovalService`, `ToolExecutor`.
- Collaborates with: `OutgoingEmail`, and `CalendarChange`, which hold the content.

## 5. Position in Workflow

- Called when: a card is saved or decided.
- Gets data from: `ApprovalService`.
- Gives data to: the table `approval`.

## 6. Important Notes

- Business rules: one approval for each run; checks in the table keep states and times consistent.
- Design patterns: entity without setters.
- Things to be careful about: the state changes only through `ApprovalRepository`, never through the entity.

## 7. My Understanding

It is the page in the notary's book, without the letter itself.
