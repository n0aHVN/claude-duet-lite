# Daily brief workflow

Five stages in a fixed order (CDL-16). A stage passes its result on only when its check succeeds. Class: `BriefWorkflow`. Contract:
[daily-brief.md](../../specs/004-daily-brief-skills/contracts/daily-brief.md)

```mermaid
flowchart TD
  U[Prepare my daily brief] --> R
  R["1 read (code)<br/>Gmail and Calendar at the same time"] --> RC{Did a source answer?}
  RC -->|none| X1[FAILED<br/>RETRIEVAL_FAILED]
  RC -->|one or both| F["2 facts (code)<br/>order, clashes, meetings that are over,<br/>open the emails that are needed"]
  F --> K{Emails without a<br/>ranking of today?}
  K -->|no| W
  K -->|yes| A["3 rank (model)<br/>high, normal, low by the rubric"]
  A --> AC{Each email once,<br/>quotes are real?}
  AC -->|wrong twice| X2[FAILED<br/>STAGE_FAILED<br/>shows only the name of the stage]
  AC -->|yes| W["4 write (model)<br/>sentences only"]
  W --> WC{Known labels, at most 5 actions,<br/>none for a meeting that is over?}
  WC -->|wrong twice| X2
  WC -->|yes| C["5 check (code)<br/>text, source numbers, end status"]
  C -->|both sources read| D[COMPLETED]
  C -->|one source missing| P[PARTIAL<br/>names the source]
  L[Time, tokens or cost used up<br/>in any stage] -.-> X3[LIMIT_REACHED]
```
