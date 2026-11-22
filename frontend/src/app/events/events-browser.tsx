"use client";

import { useEffect, useState } from "react";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { Navbar } from "@/components/navbar";
import { EventCard, getCategoryConfig } from "@/components/event-card";
import { EmptyState } from "@/components/empty-state";
import { PaginationControls } from "@/components/pagination-controls";
import { Input } from "@/components/ui/input";
import { Button } from "@/components/ui/button";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import { eventsApi } from "@/lib/api";
import { EventCategory, EventResponse, EVENT_CATEGORIES, PageResponse } from "@/lib/types";
import { humanize } from "@/lib/format";
import { EventFilters, EventOrder, parseEventFilters, toEventFiltersQuery } from "@/lib/event-filters";
import {
  CalendarSearch,
  SearchX,
  Search,
  SlidersHorizontal,
  Sparkles,
  Layers,
} from "lucide-react";

const SEARCH_DEBOUNCE_MS = 300;

/** The response together with the query it answers, so stale responses are never shown. */
type LoadResult =
  | { query: string; data: PageResponse<EventResponse>; error?: undefined }
  | { query: string; error: string; data?: undefined };

/**
 * Public event browser. Search, category, order and page live in the URL
 * (/events?q=…&category=…&order=…&page=…), so refreshing, the back button and
 * shared links all keep the same view. Sorting is done by the API across all
 * events, not within the current page.
 */
export function EventsBrowser() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const filters = parseEventFilters(searchParams);
  const { search, category, order, page } = filters;
  const query = toEventFiltersQuery(filters);

  const [result, setResult] = useState<LoadResult | null>(null);
  const isLoading = result?.query !== query;
  const events = result?.data?.content ?? [];
  const totalPages = result?.data?.totalPages ?? 0;
  const totalElements = result?.data?.totalElements ?? 0;
  const error = isLoading ? undefined : result?.error;

  // The text box updates immediately; the URL (and the request) follows after a pause.
  const [searchInput, setSearchInput] = useState(search);
  const [syncedSearch, setSyncedSearch] = useState(search);
  if (search !== syncedSearch) {
    // URL changed from outside the text box (back button, link): show it.
    setSyncedSearch(search);
    if (searchInput.trim() !== search) setSearchInput(search);
  }

  function navigate(next: EventFilters, mode: "push" | "replace") {
    const href = `${pathname}${toEventFiltersQuery(next)}`;
    if (mode === "push") router.push(href);
    else router.replace(href, { scroll: false });
  }

  useEffect(() => {
    if (searchInput.trim() === search) return;
    const timeout = setTimeout(() => {
      router.replace(`${pathname}${toEventFiltersQuery({ search: searchInput, category, order, page: 0 })}`, {
        scroll: false,
      });
    }, SEARCH_DEBOUNCE_MS);
    return () => clearTimeout(timeout);
  }, [searchInput, search, category, order, pathname, router]);

  useEffect(() => {
    let cancelled = false;
    eventsApi
      .listApproved({
        search: search || undefined,
        category: category === "ALL" ? undefined : category,
        order,
        page,
      })
      .then((data) => {
        if (cancelled) return;
        // A stale link can point past the last page (e.g. after events were removed).
        if (data.totalPages > 0 && page >= data.totalPages) {
          router.replace(
            `${pathname}${toEventFiltersQuery({ search, category, order, page: data.totalPages - 1 })}`,
            { scroll: false },
          );
          return;
        }
        setResult({ query, data });
      })
      .catch(() => {
        if (!cancelled) {
          setResult({ query, error: "Couldn't load events. Please check if the backend server is running." });
        }
      });
    return () => {
      cancelled = true;
    };
  }, [query, search, category, order, page, pathname, router]);

  function handleCategoryChange(value: EventCategory | "ALL") {
    navigate({ ...filters, category: value, page: 0 }, "replace");
  }

  function handleOrderChange(value: EventOrder) {
    navigate({ ...filters, order: value, page: 0 }, "replace");
  }

  function handlePageChange(nextPage: number) {
    navigate({ ...filters, page: nextPage }, "push");
  }

  return (
    <div className="flex min-h-full flex-col">
      <Navbar />

      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-8 sm:px-6 sm:py-12">
        {/* Page Header */}
        <div className="mb-8 flex flex-col md:flex-row md:items-end md:justify-between gap-4">
          <div>
            <div className="inline-flex items-center gap-1.5 rounded-md bg-primary/10 px-2.5 py-1 text-xs font-semibold text-primary mb-2">
              <Sparkles className="h-3.5 w-3.5" />
              <span>Campus Happenings</span>
            </div>
            <h1 className="text-3xl font-extrabold tracking-tight sm:text-4xl">
              Upcoming Events
            </h1>
            <p className="mt-1 text-sm sm:text-base text-muted-foreground">
              Discover, register, and join exciting campus activities across all societies.
            </p>
          </div>

          <div className="flex items-center gap-2">
            <Select value={order} onValueChange={(v) => handleOrderChange(v as EventOrder)}>
              <SelectTrigger className="w-48 bg-card border-border/70 text-xs">
                <SlidersHorizontal className="h-3.5 w-3.5 mr-2 text-muted-foreground" />
                <SelectValue placeholder="Sort events" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="DATE_ASC">Earliest Date First</SelectItem>
                <SelectItem value="DATE_DESC">Latest Date First</SelectItem>
              </SelectContent>
            </Select>
          </div>
        </div>

        {/* Search Bar & Category Filter Pills */}
        <div className="mb-8 space-y-4">
          <div className="relative">
            <Search className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-muted-foreground" />
            <Input
              placeholder="Search by event title, club name, or location..."
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              className="pl-10 h-11 bg-card/80 border-border/70 text-sm shadow-sm"
            />
          </div>

          {/* Category Filter Pills */}
          <div className="flex items-center gap-2 overflow-x-auto pb-2 scrollbar-none">
            <Button
              variant={category === "ALL" ? "default" : "outline"}
              size="sm"
              onClick={() => handleCategoryChange("ALL")}
              className={`rounded-full text-xs font-semibold shrink-0 gap-1.5 transition-all ${
                category === "ALL" ? "shadow-md glow-primary" : "border-border/60 hover:bg-accent/70"
              }`}
            >
              <Layers className="h-3.5 w-3.5" />
              All Categories
            </Button>

            {EVENT_CATEGORIES.map((cat) => {
              const config = getCategoryConfig(cat);
              const CatIcon = config.icon;
              const isSelected = category === cat;
              return (
                <Button
                  key={cat}
                  variant={isSelected ? "default" : "outline"}
                  size="sm"
                  onClick={() => handleCategoryChange(cat)}
                  className={`rounded-full text-xs font-semibold shrink-0 gap-1.5 transition-all ${
                    isSelected
                      ? "shadow-md glow-primary"
                      : "border-border/60 hover:bg-accent/70 text-muted-foreground hover:text-foreground"
                  }`}
                >
                  <CatIcon className="h-3.5 w-3.5" />
                  {humanize(cat)}
                </Button>
              );
            })}
          </div>
        </div>

        {/* Events Grid */}
        {isLoading ? (
          <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
            {Array.from({ length: 6 }).map((_, i) => (
              <div key={i} className="flex flex-col space-y-3 rounded-2xl border border-border/40 p-4">
                <Skeleton className="h-20 w-full rounded-xl" />
                <Skeleton className="h-6 w-3/4" />
                <Skeleton className="h-4 w-1/2" />
                <div className="pt-4 mt-auto">
                  <Skeleton className="h-4 w-full" />
                </div>
              </div>
            ))}
          </div>
        ) : error ? (
          <EmptyState
            icon={SearchX}
            title="Connection Issue"
            description={error}
          />
        ) : events.length === 0 ? (
          <EmptyState
            icon={CalendarSearch}
            title="No events found"
            description={
              search || category !== "ALL"
                ? "Try adjusting your search query or selecting a different category."
                : "There are currently no upcoming approved events. Check back soon!"
            }
          />
        ) : (
          <div>
            <div className="mb-4 text-xs font-semibold text-muted-foreground uppercase tracking-wider">
              Showing {events.length} of {totalElements} event{totalElements === 1 ? "" : "s"}
            </div>
            <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
              {events.map((event) => (
                <EventCard key={event.id} event={event} />
              ))}
            </div>
            <div className="mt-6 rounded-lg border">
              <PaginationControls
                page={page}
                totalPages={totalPages}
                totalElements={totalElements}
                onPageChange={handlePageChange}
              />
            </div>
          </div>
        )}
      </main>
    </div>
  );
}
