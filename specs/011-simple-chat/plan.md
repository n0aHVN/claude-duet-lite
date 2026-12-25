# Implementation Plan: Simple chat page

**Branch**: `011-simple-chat` (spec name; work is on `main`) | **Date**: 2026-12-24 | **Spec**: [spec.md](./spec.md)

## Summary

A new page `/chat` holds one conversation in memory. The browser sends a request to the Next.js server, which calls the
existing `POST /api/runs` with the user's session. The rules (what may be sent, what counts as an answer, which label a
reply gets) are pure functions, so they are tested without a browser. The backend does not change.

## Technical Context

**Language/Version**: TypeScript 5, Node 24.3 for the tests (the app itself runs from Node 20.9)

**Primary Dependencies**: existing only: Next.js 16.5, React 19.3, Tailwind 4

**Storage**: none; the conversation is in the memory of the page. Runs are saved by the backend, as today

**Testing**: Node's built-in test runner for the rules; a scripted browser check against a stand-in backend

**Target Platform**: current desktop browser on the local PC

**Project Type**: web application (frontend only in this feature)

**Performance Goals**: the user's message shows at once; no time added to the model's answer

**Constraints**: no key, token or backend address in browser code; replies are untrusted text; one request at a time

**Scale/Scope**: one page, one user, tens of messages

## Constitution Check

Checked before research and again after design: **pass, no exceptions**.

| Principle | How the design meets it |
|---|---|
| I. Simplest pattern | No agent work here; a page, one server function, no new library |
| II. Backend decides | The page only shows the selected path; it cannot choose one |
| III. Determinism | Limits are checked in the page, in the server function and in the backend; no automatic repeat |
| IV. Evidence | The page shows the backend's words only and names a missing reply as missing |
| V. Defence in depth | Replies are rendered as text; the session and CSRF token stay on the server |
| VI. Evaluation | Tests for success and failure of every rule, and a browser check |
| Non-negotiables | All terminal states have a label; no real mail in tests; nothing is written to Gmail or Calendar |

## Project Structure

### Documentation (this feature)

```text
specs/011-simple-chat/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── checklists/requirements.md
├── contracts/chat-page.md
└── tasks.md            # created by /speckit-tasks
```

### Source Code (repository root)

```text
frontend/lib/conversation.ts        # rules, no imports
frontend/lib/conversation.test.ts   # tests of the rules
frontend/lib/api.ts                 # startRun
frontend/app/actions.ts             # sendRequestAction
frontend/app/chat/page.tsx          # signed in, signed out, unreachable
frontend/components/Chat.tsx        # conversation and request box
frontend/components/ConnectionCard.tsx   # link to the chat
frontend/package.json, tsconfig.json     # test script, import setting
```

**Structure Decision**: rules are separate from the component, because they can then be tested without a new test library.

## Risks

- A model can take up to about two minutes (one call and one correction, 65 seconds each). The server waits 150 seconds, so
  the backend's own answer normally arrives first.
- The scripted browser check is run by hand and is not part of the repository. CDL-26 can add a browser test library if
  the page grows.

## Complexity Tracking

None.
