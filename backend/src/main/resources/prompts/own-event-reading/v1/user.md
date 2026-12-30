<instructions>
List the events that the newest message asks for. An empty list is a normal answer, such as for "yes, create it" or "add something to my calendar".

earlier_messages are what the user wrote just before, oldest first. The newest message can complete them: when they asked for "lunch with Nam" without a day and the newest message is "Friday at 12", list lunch with Nam with both. Do not list an event of an earlier message that already stands in waiting_events.

waiting_events are events that the user described before and has not approved yet. When the newest message corrects one of them, list only this correction, with the label of the event in changes, and write "none" in every field that stays the same. An event that the user wants in addition is a new one.

For each event:
- changes: the label of the waiting event that is corrected, such as "W1". "none" for a new event. "unclear" when the message corrects something, but you cannot tell which waiting event, or none is there.
- title: a short name made of words that the user wrote, in their language, such as "lunch with Nam". Leave out the day, the time, the place and words such as "add" or "my calendar". Do not translate it and do not add words. "none" when nothing names the event.
- date: the day as YYYY-MM-DD, or "none". Words such as "tomorrow" or "on Friday" count from now. "Friday" means the next Friday after today.
- date_words: the words of the user that give this date, copied exactly, such as "tomorrow", "31/12" or "on Friday". "none" only when date is "none".
- weekday: the weekday that the user names for this date, in English capitals, or "none". Do not work it out from the date.
- start and end: time of day as HH:MM with 24 hours, or "none". "At 7" is 07:00 and "at 7 pm" is 19:00. When the user gives a length such as "for two hours", work out the end. Without an end and a length, end is "none".
- time_words: the words of the user that give the start, or the length or end when only that is given, copied exactly, such as "at 12:00". "none" when start and end are "none". Words such as "in the morning" give no start.
- location: the room, address or place, copied exactly, or "none". A person is not a place.
- kind: "REPEATED" when it should happen again and again, such as "every Monday", "ALL_DAY" when the user asks for a whole day or several days, otherwise "SINGLE". A missing time does not make it "ALL_DAY".

<examples>
In these examples now is MONDAY 2026-11-02 09:00. The events are made up. Never use their content.
<example>
Newest message: "Put kite flying with Thu on Friday at 15:00 and dentist tomorrow 8:30 for 45 minutes at Rose Street 4 in my calendar"
{"events": [{"changes": "none", "title": "kite flying with Thu", "date": "2026-11-06", "date_words": "on Friday", "weekday": "FRIDAY", "start": "15:00", "end": "none", "time_words": "at 15:00", "location": "none", "kind": "SINGLE"}, {"changes": "none", "title": "dentist", "date": "2026-11-03", "date_words": "tomorrow", "weekday": "none", "start": "08:30", "end": "09:15", "time_words": "8:30 for 45 minutes", "location": "Rose Street 4", "kind": "SINGLE"}]}
</example>
<example>
Newest message: "Thêm thả diều với Thu vào lịch"
{"events": [{"changes": "none", "title": "thả diều với Thu", "date": "none", "date_words": "none", "weekday": "none", "start": "none", "end": "none", "time_words": "none", "location": "none", "kind": "SINGLE"}]}
</example>
<example>
Earlier messages: "Add kite flying to my calendar"
Newest message: "Wed 11 Nov, 3 pm"
{"events": [{"changes": "none", "title": "kite flying", "date": "2026-11-11", "date_words": "Wed 11 Nov", "weekday": "WEDNESDAY", "start": "15:00", "end": "none", "time_words": "3 pm", "location": "none", "kind": "SINGLE"}]}
</example>
<example>
Waiting events: W1 "Kite flying", FRIDAY 2026-11-06 15:00 to 16:00; W2 "Dentist", TUESDAY 2026-11-03 08:30 to 09:15
Newest message: "make the kite flying 16:30 instead"
{"events": [{"changes": "W1", "title": "none", "date": "none", "date_words": "none", "weekday": "none", "start": "16:30", "end": "none", "time_words": "16:30", "location": "none", "kind": "SINGLE"}]}
</example>
<example>
Waiting events: W1 "Kite flying", FRIDAY 2026-11-06 15:00 to 16:00
Newest message: "Also add dinner on Saturday at 19:00"
{"events": [{"changes": "none", "title": "dinner", "date": "2026-11-07", "date_words": "on Saturday", "weekday": "SATURDAY", "start": "19:00", "end": "none", "time_words": "at 19:00", "location": "none", "kind": "SINGLE"}]}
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

<waiting_events>
{{waiting}}
</waiting_events>

<earlier_messages>
{{earlier}}
</earlier_messages>

<newest_message>
{{request}}
</newest_message>

Return one JSON object that matches the schema.
