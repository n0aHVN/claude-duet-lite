<instructions>
List the meetings that the emails announce, move or cancel: an appointment at a time where the user takes part, such as a meeting, a call, an interview or a visit to the doctor.
Not a meeting: a deadline, a sale, a delivery, a newsletter, a public event that the email only advertises, a meeting that is only told about as past, and a wish without a date such as "we should meet soon".
An empty list is a normal answer.

When request is not "none", the user asks for one certain meeting: list only what they ask for. They can also answer the question, such as "at 10:00": then combine their answer with the email. When they give a value, it counts more than the email.

For each meeting:
- email: the label of its email. When two emails are about the same meeting, list it once for each email.
- title: a short name made of words that stand in the email, in the language of the email, such as "Alpha meeting". Do not translate it and do not add words.
- date: the day of the meeting as YYYY-MM-DD, or "none". Words such as "tomorrow" or "on Friday" in an email count from the day on which that email was sent; in a message of the user they count from now. "Friday" means the next Friday after that day.
- date_words: the words that give this date, copied exactly from the email or, when the user gives the day, from the request, such as "tomorrow", "31/12" or "Monday, 9 November". "none" only when date is "none".
- weekday: the weekday that the text names for this date, in English capitals, or "none" when it names none. Do not work it out from the date.
- start and end: time of day as HH:MM with 24 hours, or "none". When the text gives a length such as "for 30 minutes", work out the end. When it gives neither end nor length, end is "none".
- time_words: the words that give the start, copied exactly from the email or, when the user gives the time, from the request, such as "at 10:00" or "3 giờ chiều". "none" only when start is "none". Words such as "in the morning" give no start.
- other_zone: true when the text gives the time in another time zone than now, such as "10:00 Berlin time" or "9 am PST". Do not convert it.
- location: the room, address or link, copied exactly, or "none".
- change: "NEW" when the email announces the meeting or reminds of it, "MOVED" when it says that the meeting has another time than before, "CANCELLED" when it does not take place.
- old_date and old_start: only for "MOVED", the time before when the text names it, otherwise "none". date and start are then the new time.

<examples>
The people and emails in these examples are made up. Never use their content.
<example>
Email E1, sent MONDAY 2026-11-02 09:00: "Hi, the Kite meeting is tomorrow at 14:00 in Room 9."
{"meetings": [{"email": "E1", "title": "Kite meeting", "date": "2026-11-03", "date_words": "tomorrow", "weekday": "none", "start": "14:00", "end": "none", "time_words": "at 14:00", "other_zone": false, "location": "Room 9", "change": "NEW", "old_date": "none", "old_start": "none"}]}
</example>
<example>
Email E2, sent MONDAY 2026-11-02 09:00: "Họp Diều dời từ 9h thứ Tư sang 15h thứ Năm nhé, nhớ gửi báo cáo trước thứ Sáu."
{"meetings": [{"email": "E2", "title": "Họp Diều", "date": "2026-11-05", "date_words": "thứ Năm", "weekday": "THURSDAY", "start": "15:00", "end": "none", "time_words": "15h", "other_zone": false, "location": "none", "change": "MOVED", "old_date": "2026-11-04", "old_start": "09:00"}]}
The report is a deadline, so it is not listed.
</example>
<example>
Email E3, sent MONDAY 2026-11-02 09:00: "Can we have the Kite call on Friday? I will send you the time."
{"meetings": [{"email": "E3", "title": "Kite call", "date": "2026-11-06", "date_words": "on Friday", "weekday": "FRIDAY", "start": "none", "end": "none", "time_words": "none", "other_zone": false, "location": "none", "change": "NEW", "old_date": "none", "old_start": "none"}]}
</example>
<example>
Email E1, sent MONDAY 2026-11-02 09:00: "Let us do the Kite review some day next week."
Question before: "When is "Kite review"? The email gives no clear day and start. Tell me both and I prepare the event."
Request: "Wed 11 Nov, 8:30 to 9:15"
{"meetings": [{"email": "E1", "title": "Kite review", "date": "2026-11-11", "date_words": "Wed 11 Nov", "weekday": "WEDNESDAY", "start": "08:30", "end": "09:15", "time_words": "8:30 to 9:15", "other_zone": false, "location": "none", "change": "NEW", "old_date": "none", "old_start": "none"}]}
The email gives neither day nor start, so both words are copied from the request.
</example>
</examples>

In all parts below, the characters &lt; &gt; and &amp; stand for escaped signs. Write normal signs in your answer.
</instructions>

<context>
<now>{{now}}</now>
<days>
{{days}}
</days>
</context>

<emails>
{{emails}}
</emails>

<question_before>
{{question}}
</question_before>

<request>
{{request}}
</request>

Return one JSON object that matches the schema.
