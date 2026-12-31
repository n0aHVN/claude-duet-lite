# EmailWatchState

[Back to the index](../README.md)

[EmailWatchState.java](../../../backend/src/main/java/com/claudeduet/persistence/EmailWatchState.java) · `@Entity`, table `email_watch`

## 1. Purpose

- Exists to: remember how far the email watch has come for one user.
- Solves: after a stop the app knows from which moment it has to look for new email.

## 2. Responsibilities

1. Hold the time of the very first check.
2. Hold until when Gmail was searched.
3. Hold the failure that the user was told about last.

## 3. Key Methods

| Method | What it does |
|---|---|
| `getStartedAt()` | No email from before this time ever counts |
| `getCheckedUntil()` | Everything before this time is in the list or was looked at |
| `getLastErrorCode()` | A name of `WatchText.Problem`, or null |

### Example

| Moment | `checked_until` | `last_error_code` |
|---|---|---|
| First start at 08:00 | 08:00 | null |
| Check at 09:05 | 09:05 | null |
| Gmail fails at 09:20 | 09:05 | `GMAIL` |
| Gmail answers at 09:25 | 09:25 | null |

## 4. Dependencies

- Uses: JPA.
- Called by: `EmailWatch`, through its repository.
- Collaborates with: `FoundEmail`: this row says how far, those rows say what is open.

## 5. Position in Workflow

- Called when: a check starts, and after each part of a search.
- Gets data from: `EmailWatchStateRepository`.
- Gives data to: `EmailWatch`.

## 6. Important Notes

- Business rules: one row for each user. It holds no content.
- Design patterns: entity.
- Things to be careful about: change it only with the statements of the repository, never with `save()`: that could bring back a row that a disconnect deleted.

## 7. My Understanding

It is the bookmark of the watch.
