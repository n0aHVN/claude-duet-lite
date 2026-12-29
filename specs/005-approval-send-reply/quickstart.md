# Quickstart: Send a Reply or a New Email after Approval

## Automated
From `backend/`: `.\mvnw.cmd verify` (Docker must run). From `frontend/`: `npm test`, `npm run lint`, `npm run build`.

## By hand
Uses real email. **Send yourself an email from another address of your own first, and answer only that one.**

1. Start the app. On the home page press **Sign in again** and allow sending. The page shows "Sending: allowed".
2. In the chat: "Reply to the Alpha test email and say that I can join at 22:00". A card appears. Your Sent folder has nothing new.
3. Change 22:00 to 22:15 on the card, press **Approve and send**. The card says that it was sent. The other mailbox has one email in the same
   thread, with 22:15.
4. "Reply to the Alpha test email" gives the question what to say. Answer it. On the new card press **Deny**: nothing is sent.
5. Ask for a reply, then "make it shorter": the old card says that it was replaced.
6. Ask for a reply, then "Give me my daily brief": the card stays, and can still be approved.
7. Write "yes, send it": nothing is sent, and the app points to the card.
8. Set `APP_APPROVAL_VALID_FOR=1m`, restart, ask for a reply and wait: the card says that it expired.

New email (CDL-56), only to an address of your own:

9. "Write an email to <your second address> and ask if we can meet on Friday at 10:00": the card shows the address, a subject and the text. Change the subject
   and send. The other mailbox has one new email with your subject.
10. "Write to <the name in that address> again and say thanks": the card has the same address. In a new conversation the app asks for the address.
11. "Send a summary of my latest email to <your second address>": the app says that it cannot do this yet.

Expected results of each state: [data model](./data-model.md). Calls: [REST](./contracts/rest-api.md), [tools](./contracts/tools.md).
