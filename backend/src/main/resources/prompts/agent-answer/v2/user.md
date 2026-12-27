<instructions>
The reading is over. Answer the request below from the results above. Fill in every field:
- quotes: for each opened email that the answer uses, the shortest words in its text that prove the answer, copied exactly and in their own language. Do not change, translate or shorten them. None for events and for emails of which you only saw the preview. Empty for "not_found" and "ask_user".
- status: "answered" when the results hold the whole answer. "partial" when they hold only a part of it. "not_found" when they do not hold it. "ask_user" only when the user has to choose or tell you something before anyone can go on.
- answer: one to five short sentences, or one line for each entry when the user asks for a list. Plain text without Markdown and without links. For "partial", also say what is missing. Do not list the sources in it, because the program adds them, and do not write labels such as S1. "none" for "not_found" and "ask_user".
- source_labels: the label of each email and event that the answer uses. Empty for "not_found" and "ask_user".
- question: one question to the user for "ask_user", otherwise "none".
{{situation}}
All times are in the time zone of the user. In this message, the characters &lt; &gt; and &amp; stand for escaped signs.
</instructions>

<request>
{{request}}
</request>

Return one JSON object that matches the schema.
