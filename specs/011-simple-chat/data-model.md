# Data Model: Simple chat page

Nothing is stored. These are the shapes in the page's memory.

## Conversation
| Field | Meaning |
|---|---|
| `messages` | In order: the user's messages and the replies |
| `draft` | Text in the request box |
| `openQuestionId` | Run id of the unanswered question, or null |
| `sending` | True from sending until a reply or a problem |
| `problem` | Code of the last problem, or null; see [the contract](contracts/chat-page.md) |

## Message
| Kind | Fields |
|---|---|
| `user` | `text` |
| `reply` | `text`, `label`, `tone`, `path` and `reason` or null |

## Changes of state
| Event | Effect |
|---|---|
| Write | Changes `draft`, also while waiting |
| Send | Only if not `sending` and the text is allowed. Adds the user's message, empties the draft, sets `sending`, clears `problem` |
| Reply | Adds the reply. `openQuestionId` is the run id if the reply is a question, otherwise null |
| Problem | Sets `problem` and removes the undelivered message. Its text goes back into the draft, above anything written since. `openQuestionId` stays, except when the question is no longer accepted |
| Leave question | `openQuestionId` becomes null; the messages stay |

## Rules
- Length is counted without spaces around the text: 1 to 2000. The counting is the same as in the backend (UTF-16 units).
- The label comes from the run status and stop reason; see [the contract](contracts/chat-page.md).
