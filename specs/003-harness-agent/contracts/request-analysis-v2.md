# Contract: `request-analysis` v2

One model call for each message. It describes; `PolicyEngine` decides. The fields of v1 stay.

## Input
Capabilities, workflows and the message as in v1, plus:

```text
<conversation last_reply="answer">
User: What is my latest email?
Assistant: …
Items: S1 Email from Lan <lan@example.com>, "Alpha meeting", 2026-12-26 09:10 (read 2026-12-26 10:00)
</conversation>
```
`last_reply` is written by code: `none`, `question` or `answer`. All texts are escaped data. A further item
and every further line of a message start with two spaces, so that no text can look like a new entry.

## New fields

| Field | Values | Rule checked by code |
|---|---|---|
| `relation` | `NEW`, `ANSWER`, `FOLLOW_UP` | `ANSWER` and `FOLLOW_UP` only when there is a conversation. Code treats both alike, so `ANSWER` after a reply is accepted |
| `vague_reference` | true, false | true when it only points at one item, such as "that email", without saying which |
| `refers_to` | labels | only labels that were given; empty for `NEW` |
| `details` | `SENDER`, `SUBJECT`, `TIME`, `TITLE`, `START`, `END`, `CONTENT` | at least one when `refers_to` is not empty, otherwise empty |
| `present_state` | true, false | true when the message asks how things are now, such as "Is there a newer one?" |
| `source_clear` | true, false | false when a question about the user's own data does not show where to look; then `question` names email and calendar |

A broken rule gets one correction, then the user is asked, as in v1.

Before the selection, code decides which items are meant. A vague reference to an item stands for every item of the same kind in
the last reply, because the model tends to pick one.

## Selection, first match wins

| # | When | Path |
|---|---|---|
| 1 | Not supported | `DENY` |
| 2 | Unclear, several requests, low confidence | `CLARIFY` |
| 3 | `source_clear` is false and the intent is `LOOKUP`; a wider task reads both sources anyway | `CLARIFY`, "The request names no source" |
| 3a | `vague_reference`, several items fit, not `present_state` | `CLARIFY`, "Several emails or events of this conversation fit" |
| 3b | not `vague_reference`, the model recommends `MULTI_AGENT` and there are independent parts of two sources (added with CDL-23) | rows 4 and 5 are skipped |
| 4 | `refers_to` not empty, not `present_state`, every detail is saved for every item | `ANSWER_FROM_CONTEXT` |
| 5 | `refers_to` not empty, not `present_state` | `SINGLE_AGENT`, which gets these items |
| 6 | the rules of spec 002: workflow, several agents, one read, agent | as before |

- A detail that is empty in `evidence` counts as saved: the reply says that the source does not have it.
- `TIME` is saved for events too.
- `NEW`: the later steps get no earlier exchange and no known item.
- When `lookup-answer` finds in row 4 that the saved details do not answer the message, the run goes on as row 5, with the reason
  "The saved details did not answer this". One decision is recorded, the last one.
- Before CDL-15 row 5 answers `PATTERN_NOT_AVAILABLE`.
