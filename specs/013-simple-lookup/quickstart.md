# Quickstart: check the simple lookup

Docker Desktop must be running. Commands run in `backend/` unless stated otherwise.

## Automated
1. **Everything**: `.\mvnw.cmd verify` passes.
2. **Only this feature**: `.\mvnw.cmd test "-Dtest=FoundEntriesTests,DirectLookupTests,LookupTests,OpenRouterClientTests"`
3. **Both prompts with the real model and made-up entries** (needs the OpenRouter key, under 0.001 USD):
   `.\mvnw.cmd test "-Dtest=LiveLookupTests" "-DexcludedGroups=" "-Dgroups=live"`

## By hand, with your own mailbox and calendar
Start the app with `.\dev.cmd` in the repository folder, sign in and open the chat.

| # | Ask | Expect |
|---|---|---|
| 1 | What is my latest email | The same email that Gmail shows at the top, with a source line |
| 2 | Hôm nay tôi có cuộc họp nào? | The events of today, in Vietnamese, with source lines; or that there are none, with the period |
| 3 | Emails from nobody@example.com this week | Nothing found, with the period |

Then look at the newest rows of `span`: one `TOOL` row for each question, and no subject, sender or text anywhere.
