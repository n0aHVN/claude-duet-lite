# UserClock

[Back to the index](../README.md)

[UserClock.java](../../../backend/src/main/java/com/claudeduet/common/UserClock.java) · final class (package `common`)

## 1. Purpose

- Exists to: know the time and the time zone of the user.
- Solves: the setting `app.time-zone` can be empty, and three classes need the same rule for that.

## 2. Responsibilities

1. Make a clock from the setting.
2. Write the current time for a prompt.

## 3. Key Methods

| Method | What it does |
|---|---|
| `of()` | A clock in the given zone, or in the zone of the computer when the setting is empty |
| `describe()` | A time with weekday, offset and zone |

### Example

```text
of("Asia/Ho_Chi_Minh")  → clock in Vietnam
of("")                  → clock in the zone of the computer
describe(…)             → Friday 2026-12-25T16:00:00+07:00 (Asia/Ho_Chi_Minh)
```

## 4. Dependencies

- Uses: `java.time`.
- Called by: `DirectLookup`, `ContextAnswer`, `ConversationService`.
- Collaborates with: the setting `app.time-zone`.

## 5. Position in Workflow

- Called when: the classes above are created, and before a prompt that needs the time.
- Gets data from: the settings.
- Gives data to: prompts and source lines.

## 6. Important Notes

- Business rules: the weekday is given to the model, because models calculate it badly.
- Design patterns: static factory.
- Things to be careful about: a wrong zone name stops the app at the start, which is wanted.

## 7. My Understanding

It is the user's wristwatch.
