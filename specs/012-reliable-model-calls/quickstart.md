# Quickstart: check reliable model calls

Docker Desktop must be running. All commands run in `backend/`. No step needs a key or calls a real model.

1. **All rules**: `.\mvnw.cmd verify` passes.
2. **Only this feature**: `.\mvnw.cmd test "-Dtest=BackoffTests,RunBudgetTests,CircuitBreakerTests,CheckedCallTests,OpenRouterClientTests,ModelFailureTests"`
3. **What to look for in `ModelFailureTests`**, which sends real HTTP requests to a stand-in for OpenRouter:
   - 429, 429, then an answer: the request succeeds and the trace holds tries 1, 2, 3
   - always 503: the run fails after 4 tries; the next request makes 1 more try, and then the model is paused
   - the request after that is answered without a call
4. **Google reads did not change**: `GoogleCallsTests` pass without a changed assertion.
5. **By hand, optional**: ask something in the chat, then look at the newest rows of `span`. `sanitized_args` holds `try`.
