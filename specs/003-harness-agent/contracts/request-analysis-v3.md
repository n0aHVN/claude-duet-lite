# Contract: `request-analysis` v3

Everything in the [contract of v2](request-analysis-v2.md) stays: fields, checks and selection. Only the prompt changed
(2026-12-27), so that a short follow-up is tied to the last reply.

## Examples in the prompt

| Before | Message | Teaches |
|---|---|---|
| One email | "What does that email say?" | `FOLLOW_UP`, that email, `CONTENT` |
| Two replies, each with its own email | "what does it say" | "it" is the email of the last reply |
| One reply with two emails | "what does it say" | name both and ask which one |
| One email | "Do I have a meeting with Nam on Friday?" | `NEW`: not everything after a reply is about it |
| One email | "What is my booking code for the hotel?" | `NEW`, and still ask where to look |

- The examples stand before the context, so the real conversation and message come last.
- Each example is checked by a test with the same rules as an answer of the model.
- A source that cannot be read, such as a chat app, leads to a question and not to `DENY`.

Results: [test plan](../../../docs/08-test-and-evaluation-plan.md).
