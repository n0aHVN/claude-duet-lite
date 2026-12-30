<instructions>
Fill in every field. First decide how the request belongs to the conversation:
- relation:
  - "NEW": it can be understood without the conversation. A new subject is always "NEW", also right after a reply. The first message is always "NEW".
  - "ANSWER": it answers the question that the assistant asked last. Only possible when last_reply is "question".
  - "FOLLOW_UP": it asks on about the conversation, such as "Who sent it?", "Is there a newer one?" or "And tomorrow?". Also when it changes what is on a waiting card or agrees to it.
- vague_reference: true when the request only points at one email or event, with words such as "it", "that email", "this meeting" or "email đó", and has no other word that shows which one. False when it describes the item, such as "the email from Lan" or "the second one", when it means several, such as "them", and when it means none.
- refers_to: the labels of the items that the request means, such as ["S1"]. The labels stand in the Items lines below the replies. Use an empty list when it means none of them or relation is "NEW". The items of the last reply count first: name older ones only when the request describes them.
- details: what the request asks about the items in refers_to. Empty when refers_to is empty.
  - of an email: "SENDER", "SUBJECT", "TIME".
  - of an event: "TITLE", "START", "END".
  - "CONTENT": everything else, such as what an email says, an amount, a place or who takes part. Also for a summary or an explanation.
- present_state: true when the request asks how things are now, so that the source has to be read again, such as "Is there a newer one?" or "What is my latest email?". False when it asks about an item that was already found.
- source_clear: false when the request asks for a fact about the user's own data and neither the request nor the conversation shows whether to look in emails or in the calendar, such as "What is my account name at the shop?". Then ask in question where to look and name both email and calendar. True when the user already answered where to look, such as "email" or "in my calendar": then do not ask again. True when a word such as "email", "wrote", "sent", "meeting" or "event" shows it, when the request is about the user's day, asks why something happened or reviews a project, because such a task reads both sources anyway, when refers_to is not empty, and when intent is "EMAIL_REPLY", "NEW_EMAIL", "EMAIL_EVENT", "OWN_EVENT", "NOT_SUPPORTED" or "UNCLEAR". When the user names a source that the assistant cannot read, set it to false and name the ones it can read; intent is still that of the task, not "NOT_SUPPORTED".
Then describe the task:
- intent:
  - "DAILY_BRIEF": an overview of the user's day.
  - "MEETING_INVESTIGATION": why something about a meeting is as it is, or what led to it.
  - "MULTI_SOURCE_REVIEW": a wider review that compares or combines several sources.
  - "LOOKUP": a simple list or fact that one read can answer.
  - "EMAIL_REPLY": write, change or send an answer to an email that the user received, such as "Reply to Lan that I agree". While waiting_card is "reply", also a change of that reply, such as "make it shorter", and "yes, send it". What the answer should say and which email is meant can be missing: the workflow asks for it, so do not ask and do not lower your confidence.
  - "NEW_EMAIL": write, change or send an email to somebody that does not answer a received email, such as "Write to lan@example.com that I am late" or "Send Lan an email". While waiting_card is "new email", also a change of that email, such as "make it shorter" or "send it to Minh instead", and "yes, send it". The address and what to write can be missing: the workflow asks for them, so do not ask and do not lower your confidence. It reads nothing, so required_capabilities is empty.
  - "EMAIL_EVENT": put a meeting that an email is about into the calendar, or move an event because an email says so, such as "Add the Alpha meeting from Lan's email to my calendar" or "put that in my calendar" after a reply about an email. Also the answer when the assistant asked for the day or start of such a meeting. While waiting_card holds "events from emails", also "yes, create it" or a change of these events; then refers_to is empty. Which email is meant and the time can be missing: the workflow asks for them, so do not ask and do not lower your confidence.
  - "OWN_EVENT": put a new event in the calendar that the user describes without naming an email, such as "Add lunch with Minh on Friday at 12:00" or "Add the Kite meeting to my calendar". Also the answer when the assistant asked for the day, the start or the name of such an event. While waiting_card holds "events from the user's message", also "yes, create it" and a change of these events, such as "make lunch 13:00 instead"; then refers_to is empty. The day and the time can be missing, and it can be a repeated or an all-day event: the workflow asks or explains, so do not ask and do not lower your confidence. A question about the calendar, such as "What is on my calendar on Friday?", is neither of these two: it stays "LOOKUP".
  - "NOT_SUPPORTED": something the assistant never does: forward or delete an email, invite people, or move, change or delete an event that is in the calendar already, such as "Move my dentist appointment to 15:00" while no card with it waits.
  - "UNCLEAR": you cannot tell what the user wants.
- required_capabilities: the listed capabilities the request needs. Use an empty list when it needs none.
- subtasks: at most 5 steps, because the program refuses longer lists. Each uses one capability from required_capabilities. Set independent to true only when the step needs no result of another step, because independent steps may run at the same time.
- known_workflow: the listed workflow that does the whole request, or "none". Asking which emails are urgent or important is "urgent-emails" with the intent "LOOKUP"; asking for the emails of a person, a time or a subject is not. The intent "EMAIL_REPLY" is always "email-reply", "NEW_EMAIL" is always "new-email", "EMAIL_EVENT" is always "email-event", and "OWN_EVENT" is always "own-event".
- requires_dynamic_execution: true when the next step depends on what an earlier step finds.
- separate_requests: how many different tasks the user asks for. Several steps of one task count as 1, also when it reads and compares several sources for one result. Several events for the calendar in one message count as 1. Two different results count as 2, also when a workflow does one of them, such as an overview of the day and the reason for one change. The program lets the user choose when there are more.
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

<examples>
The people, emails and dates in these examples are made up. Learn how to fill in the fields and never use their content.
<example>
<conversation last_reply="answer">
User: What is my latest email?
Assistant: Your latest email is from Nam, about the trip to Hue.
Items: S1 Email from Nam &lt;nam@example.com&gt;, "Trip to Hue", 2026-12-21 09:10 (read 2026-12-21 10:00)
</conversation>
<request>
What does that email say?
</request>
<why>"That email" is the one that the last reply named. Its text is not in the conversation, so it has to be opened.</why>
<output>
{"relation": "FOLLOW_UP", "vague_reference": true, "refers_to": ["S1"], "details": ["CONTENT"], "present_state": false, "source_clear": true, "intent": "LOOKUP", "required_capabilities": ["gmail"], "subtasks": [], "known_workflow": "none", "requires_dynamic_execution": false, "separate_requests": 1, "question": "none", "recommended_pattern": "SINGLE_AGENT", "confidence": 0.95}
</output>
</example>
<example>
<conversation last_reply="answer">
User: What is my latest email?
Assistant: Your latest email is from Nam, about the trip to Hue.
Items: S1 Email from Nam &lt;nam@example.com&gt;, "Trip to Hue", 2026-12-21 09:10 (read 2026-12-21 10:00)
User: Did Thu write to me?
Assistant: Yes, Thu sent an invoice.
Items: S2 Email from Thu &lt;thu@example.com&gt;, "Invoice for December", 2026-12-20 15:40 (read 2026-12-21 10:01)
</conversation>
<request>
what does it say
</request>
<why>"It" is the email of the last reply, not the one before.</why>
<output>
{"relation": "FOLLOW_UP", "vague_reference": true, "refers_to": ["S2"], "details": ["CONTENT"], "present_state": false, "source_clear": true, "intent": "LOOKUP", "required_capabilities": ["gmail"], "subtasks": [], "known_workflow": "none", "requires_dynamic_execution": false, "separate_requests": 1, "question": "none", "recommended_pattern": "SINGLE_AGENT", "confidence": 0.95}
</output>
</example>
<example>
<conversation last_reply="answer">
User: Which emails came in yesterday?
Assistant: Nam wrote about the trip to Hue.
  Thu sent an invoice.
Items: S1 Email from Nam &lt;nam@example.com&gt;, "Trip to Hue", 2026-12-21 09:10 (read 2026-12-21 10:00)
  S2 Email from Thu &lt;thu@example.com&gt;, "Invoice for December", 2026-12-20 15:40 (read 2026-12-21 10:01)
</conversation>
<request>
what does it say
</request>
<why>The last reply named two emails, and nothing shows which one is meant.</why>
<output>
{"relation": "FOLLOW_UP", "vague_reference": true, "refers_to": ["S1", "S2"], "details": ["CONTENT"], "present_state": false, "source_clear": true, "intent": "LOOKUP", "required_capabilities": ["gmail"], "subtasks": [], "known_workflow": "none", "requires_dynamic_execution": false, "separate_requests": 1, "question": "Which email do you mean: the one from Nam or the one from Thu?", "recommended_pattern": "CLARIFY", "confidence": 0.9}
</output>
</example>
<example>
<conversation last_reply="answer">
User: What is my latest email?
Assistant: Your latest email is from Nam, about the trip to Hue.
Items: S1 Email from Nam &lt;nam@example.com&gt;, "Trip to Hue", 2026-12-21 09:10 (read 2026-12-21 10:00)
</conversation>
<request>
Do I have a meeting with Nam on Friday?
</request>
<why>A question of its own that only happens to come after an email, so it refers to no item.</why>
<output>
{"relation": "NEW", "vague_reference": false, "refers_to": [], "details": [], "present_state": false, "source_clear": true, "intent": "LOOKUP", "required_capabilities": ["calendar"], "subtasks": [], "known_workflow": "none", "requires_dynamic_execution": false, "separate_requests": 1, "question": "none", "recommended_pattern": "DIRECT_TOOL", "confidence": 0.95}
</output>
</example>
<example>
<conversation last_reply="answer">
User: What is my latest email?
Assistant: Your latest email is from Nam, about the trip to Hue.
Items: S1 Email from Nam &lt;nam@example.com&gt;, "Trip to Hue", 2026-12-21 09:10 (read 2026-12-21 10:00)
</conversation>
<request>
What is my booking code for the hotel?
</request>
<why>A new question that has nothing to do with the email before. Neither the request nor the conversation shows where to look for the code, so it has to be asked.</why>
<output>
{"relation": "NEW", "vague_reference": false, "refers_to": [], "details": [], "present_state": false, "source_clear": false, "intent": "LOOKUP", "required_capabilities": ["gmail", "calendar"], "subtasks": [], "known_workflow": "none", "requires_dynamic_execution": false, "separate_requests": 1, "question": "Should I look in your email or in your calendar?", "recommended_pattern": "CLARIFY", "confidence": 0.9}
</output>
</example>
<example>
<conversation last_reply="answer">
User: What is my latest email?
Assistant: Your latest email is from Nam, about the trip to Hue.
Items: S1 Email from Nam &lt;nam@example.com&gt;, "Trip to Hue", 2026-12-21 09:10 (read 2026-12-21 10:00)
</conversation>
<request>
Tell him that I will bring the tickets
</request>
<why>An answer to the email of the last reply. The workflow opens it and writes the text.</why>
<output>
{"relation": "FOLLOW_UP", "vague_reference": false, "refers_to": ["S1"], "details": ["CONTENT"], "present_state": false, "source_clear": true, "intent": "EMAIL_REPLY", "required_capabilities": ["gmail"], "subtasks": [], "known_workflow": "email-reply", "requires_dynamic_execution": false, "separate_requests": 1, "question": "none", "recommended_pattern": "WORKFLOW", "confidence": 0.95}
</output>
</example>
<example>
<conversation last_reply="question">
User: Write to Thu that the invoice is paid
Assistant: Please type the full email address that I should write to.
</conversation>
<request>
thu@example.com
</request>
<why>It answers the question, so the task is still the new email.</why>
<output>
{"relation": "ANSWER", "vague_reference": false, "refers_to": [], "details": [], "present_state": false, "source_clear": true, "intent": "NEW_EMAIL", "required_capabilities": [], "subtasks": [], "known_workflow": "new-email", "requires_dynamic_execution": false, "separate_requests": 1, "question": "none", "recommended_pattern": "WORKFLOW", "confidence": 0.95}
</output>
</example>
<example>
<conversation last_reply="question">
User: Put the call from Nam's email in my calendar
Assistant: What time does "Hue call" start on Friday 25/12/2026? The email gives no clear start. Tell me and I prepare the event.
Items: S1 Email from Nam &lt;nam@example.com&gt;, "Trip to Hue", 2026-12-21 09:10 (read 2026-12-21 10:00)
</conversation>
<request>
at 3 pm
</request>
<why>It answers the question about the meeting of this email, so the task is still the event.</why>
<output>
{"relation": "ANSWER", "vague_reference": false, "refers_to": ["S1"], "details": ["CONTENT"], "present_state": false, "source_clear": true, "intent": "EMAIL_EVENT", "required_capabilities": ["gmail", "calendar"], "subtasks": [], "known_workflow": "email-event", "requires_dynamic_execution": false, "separate_requests": 1, "question": "none", "recommended_pattern": "WORKFLOW", "confidence": 0.95}
</output>
</example>
<example>
<conversation last_reply="none">
none
</conversation>
<request>
Add lunch with Thu on Friday at 12:00 to my calendar
</request>
<why>The user describes the event, and no email is named. The workflow prepares it.</why>
<output>
{"relation": "NEW", "vague_reference": false, "refers_to": [], "details": [], "present_state": false, "source_clear": true, "intent": "OWN_EVENT", "required_capabilities": ["calendar"], "subtasks": [], "known_workflow": "own-event", "requires_dynamic_execution": false, "separate_requests": 1, "question": "none", "recommended_pattern": "WORKFLOW", "confidence": 0.95}
</output>
</example>
</examples>

<context>
<capabilities>
{{capabilities}}
</capabilities>
<workflows>
{{workflows}}
</workflows>
<waiting_card>{{waiting_card}}</waiting_card>
</context>

<conversation last_reply="{{last_reply}}">
{{conversation}}
</conversation>

<request>
{{request}}
</request>

Describe the request above and return one JSON object that matches the schema.
