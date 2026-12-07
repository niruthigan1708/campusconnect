import { describe, expect, it } from "vitest";
import { DEFAULT_EVENT_FILTERS, parseEventFilters, toEventFiltersQuery } from "./event-filters";

const parse = (query: string) => parseEventFilters(new URLSearchParams(query));

describe("parseEventFilters", () => {
  it("returns the defaults for an empty URL", () => {
    expect(parse("")).toEqual(DEFAULT_EVENT_FILTERS);
  });

  it("reads every filter and converts the page to zero-based", () => {
    expect(parse("q=hackathon&category=TECHNICAL&order=DATE_DESC&page=3")).toEqual({
      search: "hackathon",
      category: "TECHNICAL",
      order: "DATE_DESC",
      page: 2,
    });
  });

  it("falls back to defaults for invalid values instead of breaking", () => {
    expect(parse("category=PARTY&order=random&page=-4")).toEqual(DEFAULT_EVENT_FILTERS);
    expect(parse("page=abc")).toEqual(DEFAULT_EVENT_FILTERS);
    expect(parse("page=1.5")).toEqual(DEFAULT_EVENT_FILTERS);
    expect(parse("page=0")).toEqual(DEFAULT_EVENT_FILTERS);
  });

  it("trims the search text", () => {
    expect(parse("q=%20%20music%20").search).toBe("music");
  });
});

describe("toEventFiltersQuery", () => {
  it("is empty for the defaults so the plain /events URL stays clean", () => {
    expect(toEventFiltersQuery(DEFAULT_EVENT_FILTERS)).toBe("");
  });

  it("only includes values that differ from the defaults", () => {
    expect(toEventFiltersQuery({ ...DEFAULT_EVENT_FILTERS, page: 1 })).toBe("?page=2");
    expect(toEventFiltersQuery({ ...DEFAULT_EVENT_FILTERS, search: "  " })).toBe("");
  });

  it("round-trips through parseEventFilters", () => {
    const filters = { search: "open mic & poetry", category: "CULTURAL", order: "DATE_DESC", page: 4 } as const;
    const query = toEventFiltersQuery(filters);
    expect(parse(query.slice(1))).toEqual(filters);
  });
});
