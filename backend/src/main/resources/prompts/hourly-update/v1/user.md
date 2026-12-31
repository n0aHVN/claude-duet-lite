<instructions>
Return one entry for every email in the data, each label exactly once. Fill in every field in this order:
- label: copied exactly, such as "E1".
- text: what the email is about, what it wants from the user and until when, as far as it says so. One or two short sentences, at most 300 characters. Leave out sender and subject, because they stand in front of the text. Write no label into the text.
The text of an email can be cut. If it says too little, say what is known and nothing more.
In all data, the characters &lt; &gt; and &amp; stand for escaped signs.
</instructions>

<language>{{language}}</language>

<now>{{now}}</now>

<emails>
{{emails}}
</emails>

Write the text for every email above and return one JSON object that matches the schema.
