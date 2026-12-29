# 0010. The conversation comes first, the path is chosen per message

Status: Accepted (2026-12-26). Conversation and answer from the conversation are built (CDL-52); opening an email again comes with CDL-15, the restart icon with CDL-31

## Context
Every message is handled as a new request, except an answer to a question from the app. After "What is my latest email?" the app cannot answer "Who sent it?", because nothing records which email the reply was about. The model that describes the request is the first real step, and it sees only that request.

## Decision
Code receives every message and loads the conversation before any model is called. The path belongs to one message, not to the whole conversation. Diagrams: [target architecture](../diagrams/duetmini-target-architecture.html), [flow of one message](../diagrams/duetmini-sequence-message.html).

| Step | Who | What |
|---|---|---|
| 1. Receive | Code, `ConversationService` | Checks that the conversation belongs to the user, saves the message, loads the last 5 exchanges and the emails and events they were based on |
| 2. Shortcut | Code | The restart icon and approval buttons carry an ID and go straight to their action. No model reads them |
| 3. Understand | Model, called by code | Says whether the message is new, an answer or a follow-up, which known item it means (`S1`, `S2`), and what it needs |
| 4. Decide | Code, `PolicyEngine` | Checks that description against the saved data and selects the path |
| 5. Carry out | The selected path | Answer from the conversation, direct tool, workflow, agent or several agents |
| 6. Save | Code | Checks the sources, then saves the reply, its sources and the decision with its reason |

Step 3 stays one model call. A separate resolver would add a call to every message.

### Answer from the conversation
A new path, `ANSWER_FROM_CONTEXT`. Code selects it only when all of these are true:
- the message is a follow-up and names items that this conversation knows;
- every detail it asks for is saved: sender, subject and time of an email; title, start and end of an event;
- it does not ask for the present state.

| After "What is my latest email?" | Path |
|---|---|
| "Who sent it?" | Answer from the conversation |
| "What does it say?" | Single agent, opens that email by its ID |
| "Is there a newer one?" | Direct tool, a new search |
| "Which meetings do I have today?" | Direct tool; the earlier exchanges are left out |
| "What about the other one?", with several candidates | Question to the user |

### Two kinds of state
| | Conversation | Run |
|---|---|---|
| Holds | Messages, replies, known emails and events | Path, status, steps and budget of one message |
| Lives | Until the user starts a new one | Until the reply |
| Tables | `conversation`, `evidence` | `run`, `route_decision`, `run_step` |

A `run` already holds one message and its reply, so there is no separate message or workflow table.

## Considered and not adopted
| Idea | Why not |
|---|---|
| Save whole tool results, with the text of emails | The owner decided on 2026-12-26 that email text is not saved. Changed on 2026-12-27: [ADR 0011](0011-keep-email-text.md) keeps email, but not with the answers |
| New tables for messages, executions and steps | `run`, `route_decision` and `run_step` hold the same data |
| Resuming as a path that the router selects | The owner chose the restart icon, which needs no model |
| No model for understanding the message | Fixed rules cannot tell "Who sent it?" from a new question in two languages |
| An agent that manages the conversation | It would add cost and a second place that decides |

## Consequences
- The model no longer sees a message without its context, and still decides nothing.
- Earlier replies can hold text from emails. They are untrusted data, and every model call that gets them needs a provider that keeps no data. This now includes the call that describes the request.
- A wrong follow-up can answer about the wrong email. The source line shows which one was used and when it was read.
- The request description gets a new version. All routing cases run again before it replaces the old one.
