import { TrackView } from "@/components/service/TrackView";
import { upiPayee } from "@/lib/server/upi";

// Rendered per request, so the UPI payee is read at run time, never baked in at build (ADR-0021).
export const dynamic = "force-dynamic";

export default function TrackPage() {
  return <TrackView upi={upiPayee()} />;
}
