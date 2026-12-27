/** What the page shows when a source is opened. Without imports, so that Node can test it directly. */

/** The part of the backend's answer that the page uses. Times are ISO 8601. */
export type OpenedSource = {
  type: string;
  startsAt: string | null;
  endsAt: string | null;
  allDay: boolean | null;
  text: string[];
  textState: string;
  gmailUrl: string | null;
};

export type SourceProblem = "SIGNED_OUT" | "NOT_FOUND" | "FAILED";

export type SourceResult = { source: OpenedSource } | { problem: SourceProblem };

/** {@code passages} come from emails, so they are shown as text only. */
export type SourceView = { passages: string[]; note: string | null; gmailUrl: string | null };

const GMAIL = "https://mail.google.com/";

const PROBLEMS: Record<SourceProblem, string> = {
  SIGNED_OUT: "You are signed out. Sign in, then open this again.",
  NOT_FOUND: "This source cannot be opened.",
  FAILED: "This source cannot be opened right now. Please try again.",
};

/** {@code format} writes a time in the time zone of the user. */
export function sourceView(result: SourceResult, format: (time: string) => string): SourceView {
  if ("problem" in result) return { passages: [], note: PROBLEMS[result.problem], gmailUrl: null };
  const { source } = result;
  return {
    passages: source.textState === "SHOWN" ? source.text : [],
    note: note(source, format),
    gmailUrl: source.gmailUrl?.startsWith(GMAIL) ? source.gmailUrl : null,
  };
}

function note(source: OpenedSource, format: (time: string) => string): string | null {
  switch (source.textState) {
    case "SHOWN":
      return null;
    case "GONE":
      return "This email is no longer in Gmail.";
    case "NONE": {
      if (source.allDay) return "An event in Google Calendar for the whole day.";
      const times = [source.startsAt, source.endsAt].filter((time) => time !== null).map(format);
      return times.length > 0 ? `In Google Calendar: ${times.join(" – ")}` : "An event in Google Calendar.";
    }
    default:
      return "The text of this email cannot be read right now.";
  }
}
