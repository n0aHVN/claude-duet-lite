# History

[Back to the index](../README.md)

[History.java](../../../backend/src/main/java/com/claudeduet/harness/History.java) · `@Component`

## 1. Purpose

- Exists to: keep what an agent said and read within a fixed space.
- Solves: long emails fill the context, cost money in every step, and push the question out of sight.

## 2. Responsibilities

1. Estimate the size of the messages.
2. Drop the previews of older searches first.
3. Let the model write down the facts when that is not enough, and check their quotes.
4. Always keep the rules, the question and the plan.

## 3. Key Methods

| Method | What it does |
|---|---|
| `isFull()` | Whether the configured share, 75%, is used |
| `fits()` | Whether one more result has room |
| `shorten()` | Drops or summarises, and records the size before and after |

### Example

```text
Space 12,000 tokens, shortened from 9,000

before   rules · question and plan · search 1 with previews · email A · search 2 · email B     9,400
step 1   previews of search 1 go; label, sender, subject and date stay                         8,900 → enough
         still too much? →
step 2   rules · question and plan · facts:
         { "source_label": "S2", "fact": "The account name is lan_92.",
           "quote": "Account name: lan_92" }                                                   2,100
```

## 4. Dependencies

- Uses: `CheckedCall`, the prompt `agent-summary`, `ReadItems`, `AuditTrail`.
- Called by: `AgentLoop`.
- Collaborates with: `ReadItems`, which still holds the full text for checking quotes.

## 5. Position in Workflow

- Called when: before each step of the agent.
- Gets data from: the messages so far.
- Gives data to: the next model call.

## 6. Important Notes

- Business rules: the share must be from 0.70 to 0.80, otherwise the app does not start. A quote that is not in the email is refused.
- Design patterns: context compaction.
- Things to be careful about: a summary can lose a detail. Sizes are an estimate, characters divided by 3, so that a run that continues shortens at the same place.

## 7. My Understanding

It tidies the desk of the agent: old search lists into the bin, long letters replaced by a note, and the task always on top.
