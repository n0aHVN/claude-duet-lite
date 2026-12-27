# Passages

[Back to the index](../README.md)

[Passages.java](../../../backend/src/main/java/com/claudeduet/grounding/Passages.java)

## 1. Purpose

- Exists to: find the words that a model copied from an email.
- Solves: a model counts characters wrong, but it copies a sentence well. So the model copies and code finds the place.

## 2. Responsibilities

1. Clean the quote: signs around it and escaped `&lt;`.
2. Look for it in the text; white space, upper case and the form of quotation marks do not matter.
3. Return where it starts and how long it is.

## 3. Key Methods

| Method | What it does |
|---|---|
| `find(quote, text)` | The first place, or empty when the words are not there |

### Example

```text
text  = "Hello,\nthe meeting moves\n  to 15:00."
find("the meeting moves to 15:00", text) → start 7, length 30
find("the meeting moves to 16:00", text) → empty: the model invented it
```

## 4. Dependencies

- Uses: nothing.
- Called by: `EmailRanker`, `ReadItems`.
- Collaborates with: `KeptEmails` and `EvidencePassage`, which save the place.

## 5. Position in Workflow

- Called when: a model answer has quotes that must be checked.
- Gets data from: the model (quote) and Gmail (text).
- Gives data to: the check of the ranking, and the saved place.

## 6. Important Notes

- Business rules: no quote, no evidence.
- Design patterns: small helper without state.
- Things to be careful about: it proves that the words exist, not that they mean what the answer says.

## 7. My Understanding

It is the search box of a browser: I paste a sentence, it jumps to the place or says that there is none.
