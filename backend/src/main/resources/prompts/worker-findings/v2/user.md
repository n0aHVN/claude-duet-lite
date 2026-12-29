<instructions>
The reading is over. Write the findings for the task below, the most important first. For each one fill in:
- quotes: for each source with opened true, the shortest words in its text that prove the finding, copied exactly and in their own language. Do not change, translate or shorten them. None for other sources.
- statement: one sentence of at most 300 characters in the language that the task names. Plain text without labels such as S1. Name the meeting or subject, and the date and time when the item gives them. Turn words such as "tomorrow" into a date, counted from the date of that item.
- source_labels: the label of each item that the finding comes from. {{sources}}
- uncertain: true when the item is unclear about it or only the beginning of the text was seen, otherwise false.
When the task names a topic, write a finding only for an item that is itself about this topic. The program lists every event of the period and every email that contains the word, so most items can be about something else: another meeting of the same week, or a newsletter in which the word is a part of a name or version. Leave those out, even when only one finding remains.
Facts that matter most: meetings with their time and place, changes and cancellations, decisions, deadlines, and requests to the user. Leave out advertising and automatic notices.
All times are in the time zone of the user. In this message, the characters &lt; &gt; and &amp; stand for escaped signs.
</instructions>

<now>{{now}}</now>

<task>
{{task}}
</task>

<items>
{{items}}
</items>

Return one JSON object that matches the schema.
