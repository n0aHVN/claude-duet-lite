# Output format of the brief

Write in the language of the user's request. Keep names, titles and quotes in their original language. Leave out a
section only when the table says so.

| Order | Section | Content | When there is nothing |
|---|---|---|---|
| 1 | Missing sources | One line per source that could not be read | Leave out |
| 2 | Today in one sentence | The most important fact of the day | Always write it |
| 3 | Meetings | Start to end, title, clash if any, whether it is over, related email | "No events today" |
| 4 | Emails that need you | High, then normal: subject, reason, next step | "No email needs you" |
| 5 | Next actions | At most five, most urgent first | "Nothing to do" |
| 6 | For information | Number of low-priority emails, and any suspicious email | Leave out |

- The app puts source numbers in square brackets after each item, such as `[1]`, and lists the sources at the end.
- Write times as `HH:MM` in the user's time zone. Name the zone only when it differs.
- Use at most two lines per item, because the whole brief should fit on one screen.

## Example (made up)

> Could not read Gmail.
>
> **Today**: two meetings, and they overlap at 10:30.
>
> **Meetings**
> - 10:00 to 11:00 Project Alpha planning [1]
> - 10:30 to unknown Budget call, **clash** with Project Alpha planning [2]
>
> **Emails that need you**: unknown, because Gmail could not be read.
>
> **Next actions**
> 1. Decide which meeting to join at 10:30 [1][2]
