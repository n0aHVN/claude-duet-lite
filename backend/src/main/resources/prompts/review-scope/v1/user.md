<instructions>
Fill in every field:
- language: "vi" when the request is written in Vietnamese, otherwise "en".
- topic: the name of the project, person or subject that the review is about, one to three words as the user wrote them. Every word must occur in an email to be found, so give as few as possible. Words such as "inbox", "emails", "meetings", "calendar" or "week" are not a topic. "none" when the user names no topic.
- emails_from and emails_to: the first and the last day of the emails, both included, such as 2026-12-24. There are no emails of the future. "none" for both when the user names no days for them.
- events_from and events_to: the same for the calendar. "none" for both when the user names no days for it.
Days that the user names for the whole review, such as "this week", count for both. "The last 9 days" begins 9 days before today and ends today; "the next 9 days" begins today and ends 9 days after it. A week starts on Monday.
When earlier_messages is not "none", the request can go on with what was said there. Then read the values from the messages and the request together.
In the request and earlier_messages, the characters &lt; &gt; and &amp; stand for escaped signs.
</instructions>

<now>{{now}}</now>

<earlier_messages>
{{earlier_messages}}
</earlier_messages>

<request>
{{request}}
</request>

Return one JSON object that matches the schema.
