import { EVENT_CATEGORIES, EventCategory } from "./types";

/** Orders the backend can sort the whole event list by (GET /api/events?order=). */
export const EVENT_ORDERS = ["DATE_ASC", "DATE_DESC"] as const;
export type EventOrder = (typeof EVENT_ORDERS)[number];

export type EventFilters = {
  search: string;
  category: EventCategory | "ALL";
  order: EventOrder;
  /** Zero-based, as the API expects. Shown to users one-based in the URL. */
  page: number;
};

export const DEFAULT_EVENT_FILTERS: EventFilters = {
  search: "",
  category: "ALL",
  order: "DATE_ASC",
  page: 0,
};

type ReadableParams = { get(name: string): string | null };

/**
 * Reads the event browser's state from the URL. Anything missing or invalid
 * (hand-edited or stale links) falls back to the default instead of breaking
 * the page.
 */
export function parseEventFilters(params: ReadableParams): EventFilters {
  const category = params.get("category");
  const order = params.get("order");
  const page = Number(params.get("page"));

  return {
    search: params.get("q")?.trim() ?? "",
    category: EVENT_CATEGORIES.includes(category as EventCategory)
      ? (category as EventCategory)
      : "ALL",
    order: EVENT_ORDERS.includes(order as EventOrder) ? (order as EventOrder) : "DATE_ASC",
    page: Number.isInteger(page) && page >= 1 ? page - 1 : 0,
  };
}

/** Builds the query string for the URL, leaving out defaults to keep links short. */
export function toEventFiltersQuery(filters: EventFilters): string {
  const params = new URLSearchParams();
  const search = filters.search.trim();
  if (search) params.set("q", search);
  if (filters.category !== "ALL") params.set("category", filters.category);
  if (filters.order !== "DATE_ASC") params.set("order", filters.order);
  if (filters.page > 0) params.set("page", String(filters.page + 1));
  const query = params.toString();
  return query ? `?${query}` : "";
}
