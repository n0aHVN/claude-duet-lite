# EvidencePassageRepository

[Back to the index](../README.md)

[EvidencePassageRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/EvidencePassageRepository.java)

## 1. Purpose

- Exists to: read and save `EvidencePassage`.
- Solves: no SQL in the other classes.

## 2. Responsibilities

1. Save the passages of a run.
2. Give the passages of one source.

## 3. Key Methods

| Method | What it does |
|---|---|
| `findByKeyRunIdAndKeyPositionOrderByKeyStart()` | The passages of one source, in the order of the text |

### Example

```text
find…(r1, 1) → [ start 500 length 100, start 720 length 40 ]
find…(r1, 2) → [ ]   the preview was enough
```

## 4. Dependencies

- Uses: Spring Data JPA.
- Called by: `RunService`, `SourceController`.
- Collaborates with: `EvidenceRepository`.

## 5. Position in Workflow

- Called when: a run ends, and when a source is opened.
- Gets data from: PostgreSQL.
- Gives data to: `SourceController`.

## 6. Important Notes

- Business rules: none.
- Design patterns: Repository.
- Things to be careful about: it does not check the owner; `SourceController` does.

## 7. My Understanding

Spring writes this query from the long method name.
