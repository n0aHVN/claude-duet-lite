---
name: frontend-dev
description: Frontend development for Claude Duet Lite (Next.js 16, TypeScript, Tailwind). Use when adding or changing anything under frontend/ - pages, components, styling, calls to the backend.
---

# Frontend development

## Before writing code
- Next.js 16 differs from older versions. Read the relevant guide in
  `frontend/node_modules/next/dist/docs/` first (see `frontend/AGENTS.md`).
- Screens and layout: `docs/07-ui-design.md`. Endpoints and statuses: `docs/05-api-spec.md`.

## Conventions
- App Router, TypeScript, Tailwind. Components live in `frontend/components/`.
- Server components by default; add `"use client"` only for interaction.
- `cacheComponents` is on: put live data behind `<Suspense>` and call `await connection()`
  before fetching. `components/BackendStatus.tsx` is the example.
- Call the backend server-side through `frontend/lib/api.ts`. No tokens or keys in browser code.
- Always handle loading, empty, error and backend-unreachable states.
- Put rules with several cases in a file without imports in `lib/`, such as `lib/conversation.ts`, and test them
  with Node's test runner in `*.test.ts` next to it.
- Show run status and citation tags as the backend returns them; never invent progress or results.
- Email and calendar text is untrusted: render it as text, never as HTML.
- Use the project's own name and icon, not Anthropic branding.

## Verify (PowerShell, from `frontend/`)
The default Node is 16, so put Node 24 first for this command:

```powershell
$env:PATH = "$env:NVM_HOME\v24.3.0;$env:PATH"; npm test; npm run lint; npm run build
```

For a UI change, also run `npm run dev` and look at the page on http://localhost:3000.
