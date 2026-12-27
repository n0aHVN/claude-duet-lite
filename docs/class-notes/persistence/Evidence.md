# Evidence

[Back to the index](../README.md)

[Evidence.java](../../../backend/src/main/java/com/claudeduet/persistence/Evidence.java) · JPA entity (package `persistence`)

## 1. Purpose

- Exists to: keep which email or event a reply named, with a few details.
- Solves: a later question can be answered or the same email can be opened again.

## 2. Responsibilities

1. Hold the ID at Google and the time of reading.
2. Hold sender, subject and time of an email, or title, start and end of an event.
3. Keep the time of reading when a later reply uses the same item; `FoundEntries.evidence()` writes that new row.

## 3. Key Methods

| Method | What it does |
|---|---|
| `email()` | The row for an email |
| `event()` | The row for an event |

### Example

| run_id | position | source_id | retrieved_at | sender | subject | sent_at |
|---|---|---|---|---|---|---|
| r1 | 1 | gmail:18f2a | 09:00 | Lan | Budget | 01:30 |
| r2 | 1 | gmail:18f2a | **09:00** | Lan | Budget | 01:30 |

`r2` answered "Who sent it?" without reading Gmail, so the time of reading is still that of `r1`.

## 4. Dependencies

- Uses: the table `evidence`.
- Called by: `FoundEntries`, `RunService`, `ConversationService`.
- Collaborates with: `Run`; a deleted run deletes its evidence. `EvidencePassage` holds the proven places in it.

## 5. Position in Workflow

- Called when: a run ends with an answer that names sources.
- Gets data from: the entries that were read.
- Gives data to: the context of the next messages.

## 6. Important Notes

- Business rules: there is no column for the text of an email or the description of an event. An empty detail means that the source does not have it.
- Design patterns: entity with a combined key.
- Things to be careful about: a whole-day event has no time zone, so its days are saved as 00:00 UTC and `all_day` is true. As at Google, the end is the day after the last one.

## 7. My Understanding

It is the list of references below a reply, not a copy of what was read.
