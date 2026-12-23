```mermaid
sequenceDiagram
    actor U as You
    participant B as Browser (screen)
    participant S as Backend (Java, your PC)
    participant G as Google

    Note over U,G: First sign-in
    U->>B: Click "Sign in with Google"
    B->>S: 1. I want to sign in
    S-->>B: 2. Go to Google
    B->>G: 3. Type password, click Allow
    G-->>B: 4. Go back, with a one-time CODE
    B->>S: Here is the CODE
    S->>G: 5. CODE + client secret
    G-->>S: 6. Tokens (the keys)
    Note right of S: Save encrypted tokens<br/>and session in database
    S-->>B: 7. Session cookie (the ticket)
    B-->>U: "Connected"

    Note over U,G: Next day
    U->>B: Open the app
    B->>S: Show the cookie
    Note right of S: Find session,<br/>read stored tokens
    S->>G: Read mail and calendar with token
    G-->>S: Your data
    S-->>B: Results
    B-->>U: Show results
```