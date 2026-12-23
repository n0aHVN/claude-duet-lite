import { Suspense } from "react";
import { BackendStatus } from "@/components/BackendStatus";

export default function Home() {
  return (
    <main className="flex flex-1 flex-col items-center justify-center gap-4 p-8 text-center">
      <h1 className="text-3xl font-semibold tracking-tight">Claude Duet Lite</h1>
      <p className="max-w-md opacity-70">
        A bounded personal-work assistant for Gmail and Google Calendar.
      </p>
      <Suspense fallback={<p>Checking backend…</p>}>
        <BackendStatus />
      </Suspense>
    </main>
  );
}
