# Quickstart: Send an Email or Change the Calendar after Approval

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

Event from an email (CDL-29). Press **Sign in again** and allow changes in the calendar; the page shows "Creating events: allowed". Send yourself two emails from
your other address: "Alpha meeting tomorrow at 10:00 in Room 3" and "Beta meeting on <a weekday of next week> at 14:00".

12. "Give me my daily brief": below the brief one card lists both, ticked, with date, weekday and "60 minutes, default". The calendar is unchanged.
13. Untick Beta, change the end of Alpha to 10:30 and press **Approve and create**. The calendar has Alpha once, 10:00 to 10:30, without guests, and no Beta.
14. "Give me my daily brief" again: neither is proposed.
15. "Add the Beta meeting from that email to my calendar": a card with Beta. Change its time so that it overlaps with another event: the card names it, and
    Approve still works.
16. Send yourself "Let's have the Gamma meeting next week", then "Add the Gamma meeting to my calendar": the app asks for date and time. Answer: a card appears. Deny it.
17. (Removed: the app declined events without an email until CDL-58.)

Event from your own message (CDL-58). No email is needed:

18. "Add lunch on Friday at 12:00 to my calendar": a card with Lunch on the coming Friday, 12:00 to 13:00, "From your message". Then "make it 13:00 instead": a new card with 13:00, and the old one says
    that it was replaced. Approve: the calendar has it once.
19. "Add gym on Saturday at 8:00 and dinner on Saturday at 19:00 to my calendar": one card with both. Untick dinner and approve: only gym is created.
20. "Add coffee with Nam to my calendar": without a fitting email the app asks for day and time. Answer: a card appears. Deny it.
21. "Move gym to 9:00" after it was created: the app declines and gives the reason.

Moving an event (CDL-57), only with an event that you created for this test, without guests:

22. Send yourself "The Alpha meeting moves to <another day> at 15:00", then ask for the brief: the card shows old and new time. Approve: the same event has the new time,
    and there is no second one.
23. Repeat with another time, but change the event in Google Calendar before you press Approve: nothing is changed, and the app says why.

Delete the test events by hand; the app cannot do it.

Expected results of each state: [data model](./data-model.md). Calls: [REST](./contracts/rest-api.md), [tools](./contracts/tools.md). Reading a
meeting: [contract](./contracts/meeting-reading.md). Reading an own event: [contract](./contracts/own-event.md).
