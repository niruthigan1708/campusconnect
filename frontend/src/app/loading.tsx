import { Loader2 } from "lucide-react";

// Instant feedback while a route's server part loads during navigation (the
// dynamic event, edit and registrations pages). Pages then show their own
// skeletons while they fetch data from the API.
export default function Loading() {
  return (
    <div role="status" className="flex flex-1 items-center justify-center py-24">
      <Loader2 className="h-6 w-6 animate-spin text-muted-foreground" aria-hidden />
      <span className="sr-only">Loading…</span>
    </div>
  );
}
