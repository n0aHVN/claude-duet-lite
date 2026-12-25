<instructions>
Fill in every field:
- status: "answered", or "not_found" when the given data does not contain the answer.
- answer: only the value, without a sentence, because a program compares it. A time as HH:MM in 24-hour time, a date as YYYY-MM-DD, a name exactly as in the source. "unknown" when status is "not_found".
- source_ids: the id of each email or event that contains the answer. Empty when status is "not_found".
- missing_sources: every source that is marked "could not be read" below, even when you found the answer. Empty when there is none. A source that was read and has no entries is not missing.
In the data, the characters &lt; &gt; and &amp; stand for escaped signs.
</instructions>

<context>
<now>{{now}}</now>
<source_status>
{{source_status}}
</source_status>
</context>

<emails>
{{emails}}
</emails>

<events>
{{events}}
</events>

<question>
{{question}}
</question>

Answer the question above and return one JSON object that matches the schema.
