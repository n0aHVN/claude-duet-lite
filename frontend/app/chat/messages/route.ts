import { getNewMessages } from "@/lib/api";

/**
 * App messages that no page has shown yet. The page asks every few seconds, so this is no server function: those wait for
 * each other, and an answer to the user can take minutes.
 */
export async function GET(): Promise<Response> {
  const messages = await getNewMessages();
  const headers = { "Cache-Control": "no-store" };
  return messages === null ? new Response(null, { status: 502, headers }) : Response.json(messages, { headers });
}
