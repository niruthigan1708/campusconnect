import Link from "next/link";
import type { Metadata } from "next";
import { Compass } from "lucide-react";
import { Navbar } from "@/components/navbar";
import { Button } from "@/components/ui/button";

export const metadata: Metadata = {
  title: "Page not found - CampusConnect",
};

// Shown for any URL that doesn't match a route, and wherever notFound() is called.
export default function NotFound() {
  return (
    <div className="flex min-h-full flex-col">
      <Navbar />
      <main className="mx-auto flex w-full max-w-md flex-1 flex-col items-center justify-center gap-4 px-4 py-16 text-center">
        <Compass className="h-10 w-10 text-muted-foreground" aria-hidden />
        <p className="text-sm font-semibold text-primary">404</p>
        <h1 className="text-2xl font-bold tracking-tight">We couldn&apos;t find that page</h1>
        <p className="text-sm text-muted-foreground">
          The link may be broken, or the page may have been moved or removed.
        </p>
        <div className="mt-2 flex gap-2">
          <Button asChild>
            <Link href="/events">Browse events</Link>
          </Button>
          <Button asChild variant="outline">
            <Link href="/">Go home</Link>
          </Button>
        </div>
      </main>
    </div>
  );
}
