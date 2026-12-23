import { connection } from "next/server";
import { getBackendHealth } from "@/lib/api";

export async function BackendStatus() {
  await connection(); // check at request time, not at build time
  const health = await getBackendHealth();
  const dot = health === "UP" ? "bg-emerald-500" : "bg-red-500";

  return (
    <p className="flex items-center gap-2">
      <span className={`h-2.5 w-2.5 rounded-full ${dot}`} aria-hidden />
      Backend: <strong>{health === "UNREACHABLE" ? "unreachable" : health}</strong>
    </p>
  );
}
