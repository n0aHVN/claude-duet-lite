const BACKEND_URL = process.env.BACKEND_URL ?? "http://localhost:8080";

export type BackendHealth = "UP" | "DOWN" | "UNREACHABLE";

/** Server-side only, so the browser never calls the backend directly and no CORS is needed. */
export async function getBackendHealth(): Promise<BackendHealth> {
  try {
    const res = await fetch(`${BACKEND_URL}/actuator/health`, {
      cache: "no-store",
      signal: AbortSignal.timeout(2000),
    });
    const body: { status?: string } = await res.json();
    return body.status === "UP" ? "UP" : "DOWN";
  } catch {
    return "UNREACHABLE";
  }
}
