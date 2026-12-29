# FindingPairs

[Back to the index](../README.md)

[FindingPairs.java](../../../backend/src/main/java/com/claudeduet/orchestrator/FindingPairs.java) · `@Component` (package `orchestrator`)

## 1. Purpose

- Exists to: find out which email finding and which event speak about the same meeting, and whether they agree.
- Solves: "Alpha sync moves to 15:00" and "Alpha, 14:00" have no common ID, so code alone cannot match them.

## 2. Responsibilities

1. Show the model the checked findings of both workers with their labels.
2. Accept only labels that exist and fixed words.
3. Say that nothing was compared when the call fails, instead of ending the review.

## 3. Key Methods

| Method | What it does |
|---|---|
| `compare()` | The pairs, or empty when they could not be compared |

### Example

```text
E1 "Lan moves the Alpha meeting to 15:00 on 04/01"    C1 "Alpha", 2027-01-04 14:00 – 15:00
answer: {"pairs":[{"email":"E1","event":"C1","about":"TIME","relation":"DISAGREE"}]}
```

## 4. Dependencies

- Uses: `CheckedCall`, `PromptTemplate` (`review-pairs/v1`), `WorkerResult`.
- Called by: `ReviewOrchestrator`.
- Collaborates with: `ReviewText`, which writes the report from the pairs.

## 5. Position in Workflow

- Called when: both workers have findings.
- Gets data from: both worker results.
- Gives data to: the parts of the report about disagreement and agreement.

## 6. Important Notes

- Business rules: at most 10 pairs; one pair of findings can appear once for time, once for place and once for state.
- Design patterns: structured output with a validator.
- Things to be careful about: the model returns labels only, so no text of an email can get into the report through it.

## 7. My Understanding

It lays two piles of cards side by side and says which belong together. What stands on the cards it cannot change.
