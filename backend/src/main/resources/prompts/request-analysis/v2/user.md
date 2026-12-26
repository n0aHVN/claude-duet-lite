<instructions>
Fill in every field. First decide how the request belongs to the conversation:
- relation:
  - "NEW": it can be understood without the conversation. A new subject is always "NEW", also right after a reply. The first message is always "NEW".
  - "ANSWER": it answers the question that the assistant asked last. Only possible when last_reply is "question".
  - "FOLLOW_UP": it asks on about the conversation, such as "Who sent it?", "Is there a newer one?" or "And tomorrow?".
- vague_reference: true when the request only points at one email or event, with words such as "it", "that email", "this meeting" or "email đó", and has no other word that shows which one. False when it describes the item, such as "the email from Lan" or "the second one", when it means several, such as "them", and when it means none.
- refers_to: the labels of the items that the request means, such as ["S1"]. The labels stand in the Items lines below the replies. Use an empty list when it means none of them or relation is "NEW". The items of the last reply count first: name older ones only when the request describes them.
- details: what the request asks about the items in refers_to. Empty when refers_to is empty.
  - of an email: "SENDER", "SUBJECT", "TIME".
  - of an event: "TITLE", "START", "END".
  - "CONTENT": everything else, such as what an email says, an amount, a place or who takes part. Also for a summary or an explanation.
- present_state: true when the request asks how things are now, so that the source has to be read again, such as "Is there a newer one?" or "What is my latest email?". False when it asks about an item that was already found.
- source_clear: false when the request asks for a fact about the user's own data and neither the request nor the conversation shows whether to look in emails or in the calendar, such as "What is my account name at the shop?". Then ask in question where to look and name both email and calendar. True when the user already answered where to look, such as "email" or "in my calendar": then do not ask again. True when a word such as "email", "wrote", "sent", "meeting" or "event" shows it, when the request is about the user's day, asks why something happened or reviews a project, because such a task reads both sources anyway, when refers_to is not empty, and when intent is "NOT_SUPPORTED" or "UNCLEAR". When the user names a source that the assistant cannot read, set it to false and name the ones it can read.
Then describe the task:
- intent:
  - "DAILY_BRIEF": an overview of the user's day.
  - "MEETING_INVESTIGATION": why something about a meeting is as it is, or what led to it.
  - "MULTI_SOURCE_REVIEW": a wider review that compares or combines several sources.
  - "LOOKUP": a simple list or fact that one read can answer.
  - "NOT_SUPPORTED": something the assistant never does: send or delete an email, change or delete an event, or invite people.
  - "UNCLEAR": you cannot tell what the user wants.
- required_capabilities: the listed capabilities the request needs. Use an empty list when it needs none.
- subtasks: at most 5 steps, because the program refuses longer lists. Each uses one capability from required_capabilities. Set independent to true only when the step needs no result of another step, because independent steps may run at the same time.
- known_workflow: the listed workflow that does the whole request, or "none".
- requires_dynamic_execution: true when the next step depends on what an earlier step finds.
- separate_requests: how many different tasks the user asks for. Several steps of one task count as 1, also when it reads and compares several sources for one result. Two different results count as 2, also when a workflow does one of them, such as an overview of the day and the reason for one change. The program lets the user choose when there are more.
- question: one specific question that would make the request clear, or "none". It is required when intent is "UNCLEAR" and when source_clear is false. When there are several tasks, ask which one to do first.
- recommended_pattern: the simplest one that fits, because each added step costs more:
  - "WORKFLOW": known_workflow is not "none".
  - "ANSWER_FROM_CONTEXT": refers_to is not empty, present_state is false and details does not hold "CONTENT".
  - "DIRECT_TOOL": one read answers the request.
  - "SINGLE_AGENT": the next step depends on what is found.
  - "MULTI_AGENT": at least two large, independent subtasks.
  - "CLARIFY": the user must answer a question first.
  - "DENY": intent is "NOT_SUPPORTED".
- confidence: from 0 to 1, how sure you are that this description is right.
When relation is "ANSWER" or "FOLLOW_UP", describe the whole task that the conversation and the request give together. When it is "NEW", leave the conversation out.
In the request and the conversation, the characters &lt; &gt; and &amp; stand for escaped signs.
</instructions>

<context>
<capabilities>
{{capabilities}}
</capabilities>
<workflows>
{{workflows}}
</workflows>
</context>

<conversation last_reply="{{last_reply}}">
{{conversation}}
</conversation>

<request>
{{request}}
</request>

Describe the request above and return one JSON object that matches the schema.
