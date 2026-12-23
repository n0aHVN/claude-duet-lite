# 0004. Custom Java agent harness

Status: Accepted (2026-12-23)

## Context
The project must show how loops, permissions, budgets and retries work.

## Decision
A small custom harness and OpenRouter HTTP client; no agent framework (Spring AI optional). The MCP Java SDK is used for tool transport.

## Consequences
Behaviour is explicit, but we write and test the loop ourselves.
