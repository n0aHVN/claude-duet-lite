<instructions>
Return one entry for every email in the data, each label exactly once. Fill in every field in this order:
- label: copied exactly, such as "E1".
- quote: the few words of the text that best show why the email matters, at most one sentence, copied exactly. "none" only when the priority is low.
- reason: why the email has this priority, in one short sentence of at most 150 characters, in the language of the request. Say what has to be done and until when, if the email says so.
- uncertain: true when the text does not show clearly what is needed or two levels fit equally well. Then take the lower one.
- suspicious: true when the email asks for a password, a payment or changed account data. Then the priority is "low".
- priority: "high", "normal" or "low" by the rubric. "Today" in the rubric is the date in now.
The text of an email can be cut. An email about one of the meetings below that is moved or cancelled today is high.
In all data, the characters &lt; &gt; and &amp; stand for escaped signs.
</instructions>

<rubric>
{{rubric}}
</rubric>

<now>{{now}}</now>

<meetings_today>
{{meetings}}
</meetings_today>

<emails>
{{emails}}
</emails>

<request>
{{request}}
</request>

Rank every email above and return one JSON object that matches the schema.
