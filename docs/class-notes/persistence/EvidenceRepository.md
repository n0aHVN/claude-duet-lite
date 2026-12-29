# EvidenceRepository

[Back to the index](../README.md)

[EvidenceRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/EvidenceRepository.java) · Spring Data repository (package `persistence`)

## 1. Purpose

- Exists to: read and save the sources of replies.
- Solves: the sources of several runs are read with one query.

## 2. Responsibilities

1. Find the evidence of several runs in the order of each reply.

## 3. Key Methods

| Method | What it does |
|---|---|
| `findByKeyRunIdInOrderByKeyPosition()` | The rows of the given runs |

### Example

```text
findByKeyRunIdInOrderByKeyPosition([r1, r2]) → r1/1, r2/1, r1/2
```

## 4. Dependencies

- Uses: `Evidence`.
- Called by: `ConversationService`, `RunService`.
- Collaborates with: PostgreSQL.

## 5. Position in Workflow

- Called when: a context is loaded, and when a run ends.
- Gets data from: the table `evidence`.
- Gives data to: `ConversationContext`.

## 6. Important Notes

- Business rules: the caller has already checked that the runs belong to the user.
- Design patterns: repository.
- Things to be careful about: the rows of different runs are mixed, so group them by run.

## 7. My Understanding

It fetches the reference lists of a few replies at once.
