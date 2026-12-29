# Contract: Tools

All belong to the caller `APPROVAL`. No model gets their description, and any other caller is refused with `PERMISSION_DENIED`.

| Tool | Arguments | Decision | Result |
|---|---|---|---|
| `gmail_send_reply` | message_id, thread_id, to, subject, text, approval_id | `ASK`: runs only through an approved call | ID of the sent email |
| `gmail_send_new` | to, subject, text, approval_id | `ASK`: runs only through an approved call | ID of the sent email |
| `gmail_find_sent` | approval_id, since | `ALLOW` | ID of the sent email, or nothing found |

## Checks before an email is sent, in this order
1. The tool is on the list for this caller, and the arguments have the right form.
2. The card is in state `SENDING`, belongs to the user of the run, was approved before `expires_at` and less than 60 seconds ago, and its fingerprint
   equals the one of these arguments.
3. Google granted `gmail.send` and `gmail.readonly`.
4. No `send-email` row exists for this run; it is inserted now.
5. Reply: the answered email still exists, and its sender has the address `to`. New email: `to` stands in a message that the user typed in this
   conversation (research R12).

A failure of 1 to 5 sends nothing. The request goes out once, without a retry.

## Error codes
`PERMISSION_DENIED`, `INVALID_ARGUMENTS`, `NOT_FOUND`: certainly not sent. `RESULT_UNKNOWN` and every other failure: unclear, so the app looks for the
mark of the email.

## Gmail requests of the app
The three reads of today, `messages.send` in one place, and the same reads for the check. A test reads the compiled code and fails for any other.
