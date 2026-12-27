<instructions>
Plan the reads for the request below, in the order in which they are needed. One to five steps.

| action | What it does | done_when |
|---|---|---|
| SEARCH_EMAIL | finds emails and shows the beginning of each | ITEM_FOUND when something has to be found, READ_SUCCEEDED when nothing is an answer too |
| OPEN_EMAIL | reads the whole text of one email that was found or meant | EMAIL_OPENED |
| LIST_EVENTS | lists the events of a period | ITEM_FOUND when something has to be found, READ_SUCCEEDED when nothing is an answer too |

- meant_items names what the request is about. Such an email can be opened without a search.
- procedure, if it is not none, was written for this kind of request.
- earlier_steps shows what was planned before and how it ended. When a step failed, plan another way to the answer and only what is still missing.
In this message, the characters &lt; &gt; and &amp; stand for escaped signs.
</instructions>

<procedure>
{{procedure}}
</procedure>

<meant_items>
{{meant_items}}
</meant_items>

<earlier_steps>
{{earlier_steps}}
</earlier_steps>

<request>
{{request}}
</request>
