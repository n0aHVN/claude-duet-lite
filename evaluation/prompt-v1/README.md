# Prompt v1: email analysis

Applies P01 (instruction and context design) to the project. One email goes in; one checked JSON object comes out.

| What | Where |
|---|---|
| System prompt, instructions with reasons, data in XML tags | [system.md](../../backend/src/main/resources/prompts/email-analysis/v1/system.md), [user.md](../../backend/src/main/resources/prompts/email-analysis/v1/user.md) |
| Output contract | [schema.json](../../backend/src/main/resources/prompts/email-analysis/v1/schema.json) |
| Validator | [OutputValidator.java](../../backend/src/main/java/com/claudeduet/llm/OutputValidator.java) |
| Five made-up emails | [emails/](emails/) |
| Model outputs and log | `outputs/` and `validator.log`, written by the [sample command](../../docs/09-runbook.md#prompt-samples-cdl-12) |

## Reading the log
- `PASS` or `FAIL at json / schema / rules`: the validator's result. A failed answer is sent back once with its errors.
- `match` or `MISMATCH`: comparison with the known answer in the email file. The model never sees that answer.
  An output can pass the validator and still be wrong, so both are shown.
