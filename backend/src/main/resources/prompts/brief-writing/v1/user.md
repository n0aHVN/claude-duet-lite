<instructions>
The procedure says what a good overview is. You write only these parts of it:
- language: "vi" when the request is in Vietnamese, otherwise "en".
- today: the most important fact of the day in one short sentence, such as a clash or a deadline. Say nothing about a source in missing_sources. "none" when parts is "emails only".
- emails: one entry for every given email, each label exactly once. line says why it matters and the next step, from its reason and text. Do not repeat sender, subject or priority, because the program writes them.
- meeting_notes: one entry when an email is about one of the meetings. If the email and the meeting disagree, for example about the time, name both values and do not choose. A clash is already marked by the program, so a meeting without such an email gets no entry. Empty when there is none or parts is "emails only".
- next_actions: at most five, most urgent first. Each starts with a verb and names the labels of the meetings and emails that it comes from. Never about a meeting that is over. Empty when nothing is to be done or parts is "emails only".
Never write a label such as E1 or M1 inside a sentence, because the user does not know them.
In all data, the characters &lt; &gt; and &amp; stand for escaped signs.
</instructions>

<procedure>
{{procedure}}
</procedure>

<context>
<now>{{now}}</now>
<parts>{{parts}}</parts>
<missing_sources>{{missing_sources}}</missing_sources>
</context>

<meetings>
{{meetings}}
</meetings>

<emails>
{{emails}}
</emails>

<request>
{{request}}
</request>

Write the parts for the request above and return one JSON object that matches the schema.
