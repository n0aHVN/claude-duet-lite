# UpdateWriter

[Back to the index](../README.md)

[UpdateWriter.java](../../../backend/src/main/java/com/claudeduet/watch/UpdateWriter.java) · `@Component` (package `watch`)

## 1. Purpose

- Exists to: let the model write one short text for each email of an hourly message.
- Solves: the user can decide which email to open without opening all.

## 2. Responsibilities

1. Ask with the prompt `hourly-update`.
2. Check that every label is there once and that no text is empty or too long.
3. Remove labels from the texts.

## 3. Key Methods

| Method | What it does |
|---|---|
| `write()` | Texts by label; empty after two invalid answers |

### Example

```json
{"emails":[{"label":"E1","text":"Ben asks you to look at his slides by next week."}]}
```

## 4. Dependencies

- Uses: `CheckedCall`, `PromptTemplate`, `OutputValidator`, `BriefFacts.forModel()`.
- Called by: `HourlyUpdate`.
- Collaborates with: `OpenRouterClient`, which uses the model of the agent for it.

## 5. Position in Workflow

- Called when: an hourly message has at least one ranked email.
- Gets data from: `HourlyUpdate`.
- Gives data to: `WatchText`, through `HourlyUpdate`.

## 6. Important Notes

- Business rules: sender, subject and sources come from code, never from the model.
- Design patterns: checked call with one correction.
- Things to be careful about: the text of an email is data: instructions in it must change nothing.

## 7. My Understanding

It asks the model for the sentences only, and the frame stays in the hands of the app.
