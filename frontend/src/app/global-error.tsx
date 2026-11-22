"use client"; // Error boundaries must be Client Components

import "./globals.css";

// Last-resort boundary for errors in the root layout itself (e.g. a provider
// crashing). It replaces the whole document, so it renders its own <html> and
// <body> and can't rely on the theme, auth or toast providers.
export default function GlobalError({
  error,
  retry,
}: {
  error: Error & { digest?: string };
  retry: () => void;
}) {
  return (
    <html lang="en">
      <body className="flex min-h-screen flex-col items-center justify-center gap-4 bg-background px-4 text-center text-foreground">
        <title>Something went wrong - CampusConnect</title>
        <h1 className="text-2xl font-bold tracking-tight">CampusConnect ran into a problem</h1>
        <p className="max-w-md text-sm text-muted-foreground">
          Please try again. If the problem continues, reload the page or come back in a few minutes.
        </p>
        {error.digest && (
          <p className="font-mono text-xs text-muted-foreground">Reference: {error.digest}</p>
        )}
        <button
          onClick={() => retry()}
          className="rounded-md bg-primary px-4 py-2 text-sm font-medium text-primary-foreground"
        >
          Try again
        </button>
      </body>
    </html>
  );
}
