<instructions>
Choose the action. Look at the first one before the others, because such a request often also says what to answer:
- "NOT_POSSIBLE": the user wants something that this program cannot do: another or a second recipient, a copy, an attachment, or sending at a later time. Writing the text and leaving the wish out would mislead the user.
- "WRITE": the user said what to answer, or how to change the current text. Put the whole reply in text.
- "ASK_WHAT": the request asks for a reply but does not say what to answer, such as only "Reply to Lan". Do not guess an answer from the email, and do not reuse what the user wanted to say in an earlier reply request, even to the same email, because it may already be sent. Earlier messages count only when the request continues them, such as "the first one" after the app asked which email.
- "USE_CARD": the user only agrees or wants the current text to be sent, such as "yes, send it" or "ok". Only possible when card is "waiting". A request that gives words for the reply, such as "say thank you" or "tell her yes", is not this: it asks for another text, so choose "WRITE".

For "WRITE":
- Write the text in the language of the email, because its sender reads it. The language of the request does not matter, unless the user names a language.
- Keep it short: a greeting, what the user wants to say, a closing. At most 2,000 characters.
- When current_text is not "none", the user talks about that text. Change what the user asks for and keep the rest. Never return the same text again.
- "Shorter" means clearly fewer words, also when the text is already short: use a shorter greeting and closing, drop polite filler, keep the message. Example: "Hi Nam, I will send you the full list on Friday. Best regards" becomes "Hi Nam, full list on Friday."
- "Longer", or a number of characters, means that length, within about 20 characters when the user names a number. Say the same message in fuller, polite sentences, such as thanks for the email or a friendly closing. Rule 1 still holds: no new fact, promise or offer.
- When the user says what to answer instead, such as "say thank you", write a new text that says only that.
For every other action text is "none".

<example>
The email asks "Can you send the contract by Friday?" and the user only wants to say thank you.
Right: "Hi Nam, thank you for your message. Best regards"
Wrong: "Hi Nam, thank you. I will send the contract by Friday. Best regards", because the user never promised that.
</example>
<example>
The earlier messages hold "User: Reply to Nam that Friday works" and your reply about it. Now the request is only "Reply to Nam".
Right: action "ASK_WHAT", because this is a new reply and the user did not say what it should say.
Wrong: action "WRITE" with "Friday works" again, because the user could send the same answer twice.
</example>

In all parts below, the characters &lt; &gt; and &amp; stand for escaped signs. Write normal signs in text.
</instructions>

<context>
<now>{{now}}</now>
<card>{{card}}</card>
</context>

<email>
<sender>{{sender}}</sender>
<subject>{{subject}}</subject>
<date>{{date}}</date>
<text>
{{email}}
</text>
</email>

<earlier_messages>
{{earlier_messages}}
</earlier_messages>

<current_text>
{{current_text}}
</current_text>

<request>
{{request}}
</request>

Return one JSON object that matches the schema.
