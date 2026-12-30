"use client";

import { useId, useState } from "react";
import { openSourceAction } from "@/app/actions";
import type { Source } from "@/lib/conversation";
import { sourceView, type SourceView } from "@/lib/source";

const TIME = new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" });

/** The sources below a reply. Nothing is read from Gmail before one is opened. */
export function Sources({ runId, sources }: { runId: string; sources: Source[] }) {
  if (sources.length === 0) return null;
  return (
    <div className="text-sm">
      <p className="opacity-70">Sources</p>
      <ol className="flex flex-col gap-1">
        {sources.map((source) => (
          <li key={source.position}>
            <SourceItem runId={runId} source={source} />
          </li>
        ))}
      </ol>
    </div>
  );
}

/** One source that opens below its line. */
export function SourceItem({ runId, source }: { runId: string; source: Pick<Source, "position" | "line"> }) {
  const [open, setOpen] = useState(false);
  const [view, setView] = useState<SourceView | null>(null);
  const id = useId();

  async function toggle() {
    setOpen(!open);
    if (open) return;
    // Read every time, because the email can be deleted meanwhile
    setView(null);
    try {
      setView(sourceView(await openSourceAction(runId, source.position), (time) => TIME.format(new Date(time))));
    } catch {
      setView(sourceView({ problem: "FAILED" }, String));
    }
  }

  return (
    <>
      <button
        type="button"
        aria-expanded={open}
        aria-controls={id}
        onClick={() => void toggle()}
        className="text-left underline underline-offset-4 wrap-anywhere"
      >
        [{source.position}] {source.line}
      </button>
      <div id={id} role="status" hidden={!open} className="mt-1 mb-2 border-l-2 border-current/25 pl-3">
        {view === null && <p className="opacity-70">Opening…</p>}
        {/* Text from an email: text only, no HTML and no links */}
        {view?.passages.map((passage, index) => (
          <p key={index} className="whitespace-pre-wrap wrap-anywhere">
            “{passage}”
          </p>
        ))}
        {view?.note && <p className="opacity-70">{view.note}</p>}
        {view?.gmailUrl && (
          <a href={view.gmailUrl} target="_blank" rel="noopener noreferrer" className="underline underline-offset-4">
            Open in Gmail
          </a>
        )}
      </div>
    </>
  );
}
