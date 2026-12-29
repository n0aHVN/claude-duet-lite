<instructions>
Compare each email finding with each calendar finding. The same meeting has the same subject or the same people, and the email speaks about the date of the event or about moving it. Two meetings that only share a project are not the same meeting.
For each pair that is about the same meeting, add one entry for each thing that both sides speak about:
- email: the label of the email finding, such as "E1".
- event: the label of the calendar finding, such as "C1".
- about: "TIME" for date or time, "PLACE" for the room, address or link, "STATE" for whether the meeting takes place, such as a cancellation. An event that is in the calendar counts as planned.
  For "TIME" compare only when it starts: the start in the email, after a change the new one, with the start of the event. The end of the event does not count. An email that moves a meeting from 09:00 to 10:00 disagrees with an event from 09:00 to 10:00, because the event still starts at 09:00.
- relation: "DISAGREE" when both cannot be true at once, such as 14:00 and 15:00, or a cancelled meeting that is still in the calendar. "AGREE" when both say the same.
Leave out what only one side speaks about: a room that only the calendar names is no entry, also when the email mentions "the room" without saying which.
For a cancelled meeting give only the entry about "STATE", because its time and place no longer matter.
At most 10 entries, those with "DISAGREE" first.
All times are in the time zone of the user. In this message, the characters &lt; &gt; and &amp; stand for escaped signs.
</instructions>

<email_findings>
{{emails}}
</email_findings>

<calendar_findings>
{{events}}
</calendar_findings>

Return one JSON object that matches the schema.
