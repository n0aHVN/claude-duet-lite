# Contract: chat page

Changed by [spec 003](../../003-harness-agent/contracts/rest-api.md) (CDL-52): the page loads the latest conversation, sends
`conversationId`, and has a button "New conversation" instead of "Ask something else". The rows below are up to date.

## `/chat`
| Visitor | Shows |
|---|---|
| Signed in | Conversation, request box, link to the start page |
| Signed out | A request to sign in and the Google sign-in link; no request box |
| Backend or database not answering | A message that says so; no request box |

## Label of a reply
The first matching row counts.

| Status | Stop reason | Label |
|---|---|---|
| any | `CLARIFICATION_ASKED` | Question |
| any | `DECLINED` | Declined |
| any | `PATTERN_NOT_AVAILABLE` | Not available yet |
| none, no reply yet | none | No reply |
| `COMPLETED` | other | Done |
| `PARTIAL` | any | Partly done |
| `LIMIT_REACHED` | any | Limit reached |
| `WAITING_APPROVAL` | any | Waiting for approval |
| `FAILED` | other | Failed |
| unknown | any | the status itself |

## Path of a reply
| Selected pattern | Text |
|---|---|
| `WORKFLOW` | Workflow, with its name if the backend gave one |
| `SINGLE_AGENT` | Single agent |
| `MULTI_AGENT` | Multi-agent |
| `DIRECT_TOOL` | Direct lookup |
| `ANSWER_FROM_CONTEXT` | From the conversation |
| `CLARIFY` | Ask back |
| `DENY` | Decline |
| unknown | the pattern itself |

## Problems (no reply)
| Code | When | Text says |
|---|---|---|
| `UNREACHABLE` | Before the request is sent: no connection, an error, or no answer within 20 seconds, for example because the database is off | Check that the backend and the database run, then send again |
| `SIGNED_OUT` | No session, or `401` | Sign in again |
| `NO_REPLY` | The connection ended or 150 seconds passed after the request was sent | It may still have been handled; send again only if needed |
| `NOT_ACCEPTED` | `400` `INVALID_REQUEST` | The app did not accept the text; change it |
| `CONVERSATION_CLOSED` | `400` `INVALID_CONVERSATION` | The conversation can no longer be continued; the next message starts a new one |
| `BACKEND_FAILED` | Any other answer | The app had an error; try again |
