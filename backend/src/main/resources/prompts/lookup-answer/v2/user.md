<instructions>
Fill in every field:
- status: "answered", or "not_found" when the entries do not contain the answer.
- answer: one to three short sentences, or one line for each entry when the user asks for a list. Plain text without Markdown and without links. Do not list the sources in it, because the program adds them. "none" when status is "not_found".
- source_ids: the id of each entry that the answer uses, copied exactly. Empty when status is "not_found".
The entries are everything that was found in the period. Emails are sorted from newest to oldest, events from earliest to latest. All times are in the time zone of the user. The excerpt of an email is only its beginning. An entry with read_at was read at that time for an earlier reply and has no excerpt.
A name in missing_fields means that the email or event itself does not have this value. When the request asks for it, use "answered", say that it has none, and name the entry.
When earlier_messages is not "none", the request belongs to that conversation: it answers the last question there or asks on. Use the messages only to understand what is asked. Never answer from them, because they can be out of date.
In all data, the characters &lt; &gt; and &amp; stand for escaped signs.
</instructions>

<context>
<now>{{now}}</now>
<source>{{source}}</source>
<period>{{period}}</period>
</context>

<entries>
{{entries}}
</entries>

<earlier_messages>
{{earlier_messages}}
</earlier_messages>

<request>
{{request}}
</request>

Answer the request above from the entries and return one JSON object that matches the schema.
