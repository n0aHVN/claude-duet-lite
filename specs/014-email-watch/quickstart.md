# Quickstart: Email Watch

How to prove that the feature works. Details: [data model](./data-model.md), [watch](./contracts/watch.md), [API](./contracts/api.md).

## Automated tests

Docker must be running. From `backend/`: `.\mvnw.cmd verify`. From `frontend/`: `npm test`, `npm run lint`, `npm run build`.

| Proof | Expected |
|---|---|
| Very first check | Only state is saved, nothing is reported |
| Several signals at once, and one during a check | One check, and one more after it |
| 12 signals without new email | No model call, no message, no run left |
| 20 emails, 5 urgent, with a stop before and after each step | Each urgent one is reported once, no other more than once |
| Catch-up after a night with 2 urgent and 9 other emails | One message with the 2; the 9 never appear |
| Off for 3 days | One notice names the period; email of the last 24 hours is read |
| End of an hour with normal, low and not classified emails | One message in this order; a second call for the same hour writes nothing |
| Model fails, Gmail fails, Pub/Sub fails or is not set up | List made by code; one notice, not one for each check |
| Email with instructions, email that only claims to be urgent | No action; the priority follows the content |
| Disconnect during a check | No message, both tables empty |
| Open question or card, then an app message | The answer and the button work as before |

## Hand test of CDL-47

First set up Pub/Sub with the steps in the [runbook](../../docs/09-runbook.md#gmail-signals-cdl-47). Restart the backend, so that V13 runs, and open the chat.

1. After the start nothing appears, and no notice about the signals.
2. Send yourself an email from another account that needs an answer today. An "Urgent" message appears without reloading, usually within a minute.
3. Send an ordinary email. Nothing appears until the full hour, then an "Hourly update" appears.
4. Type half a sentence and let a message arrive. The text stays.
5. Stop the backend, send one urgent and one ordinary email, start it again. One message reports only the urgent one.
6. Set the variable `EMAIL_WATCH` to `false` and restart. No message appears any more.

## Hand test of CDL-49

1. Press Reply on the urgent message and write `What does it say?`. The answer is about that email and shows it as the source.
2. Press Reply on an older app message and ask the same. The answer is about the older email.
3. Without the button, ask by the name of the sender.
4. Press Reply and write `Reply that I will come`. The usual card appears. Press Deny.
