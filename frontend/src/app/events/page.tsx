import { Suspense } from "react";
import { EventsBrowser } from "./events-browser";
import Loading from "../loading";

// EventsBrowser reads its filters from the URL (useSearchParams), so it renders
// on the client; the Suspense boundary lets the rest of the route prerender.
export default function EventsPage() {
  return (
    <Suspense fallback={<Loading />}>
      <EventsBrowser />
    </Suspense>
  );
}
