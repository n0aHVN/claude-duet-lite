<instructions>
Fill in every field:
- keywords: words that surely occur in the email, such as the name of a project. Every word must occur in it, so give as few as possible. "none" when the question names no topic, and always when source is "calendar". Words such as "latest", "email" or "meeting" are not a topic.
- sender: the name or address of the person who wrote the email, or "none". Always "none" when source is "calendar".
- from and to: the period, as ISO 8601 with the offset of now, such as 2026-12-24T00:00:00+07:00. One day goes from 00:00 to 00:00 of the next day, and a week starts on Monday. "none" for both when the question names no period: the program then searches the last 7 days of email, or the next 7 days of the calendar.
- unread_only: true only when the user asks for unread emails.
- max_results: the number of emails that the user asks for, such as 1 for the latest email. Otherwise 20, also for every question about the calendar.
When earlier_messages is not "none", the request answers the last question there. Search for what the messages and the answer ask together.
In the request and earlier_messages, the characters &lt; &gt; and &amp; stand for escaped signs.
</instructions>

<context>
<now>{{now}}</now>
<source>{{source}}</source>
</context>

<earlier_messages>
{{earlier_messages}}
</earlier_messages>

<request>
{{request}}
</request>

Give the search values for the request above and return one JSON object that matches the schema.
