import { expect, test } from "bun:test";
import { readFileSync } from "node:fs";
import { docs } from "../website/src/lib/docs";
import { search, type SearchEntry } from "../website/src/lib/search";
import { llmsText, searchIndex } from "../scripts/docs-index";

// Intent: TRC-55 plan, feature 2. Search reads section text from the docs, ranks
// title matches before heading matches before text matches, and every hit holds
// every word typed.
const pages = docs.map((doc) => ({
  slug: doc.slug,
  title: doc.title,
  markdown: readFileSync(`docs/${doc.file}`, "utf8"),
}));
const entries: SearchEntry[] = searchIndex(pages);

test("search finds words that only appear in a section's text", () => {
  const hits = search(entries, "Body2D");
  expect(hits.length).toBeGreaterThan(0);
  for (const hit of hits)
    expect(`${hit.title} ${hit.section} ${hit.text}`.toLowerCase()).toContain(
      "body2d",
    );
});

test("title matches rank before text-only matches", () => {
  const hits = search(entries, "worlds physics");
  const titleHits = hits.filter(
    (hit) =>
      /worlds/.test(hit.title.toLowerCase()) &&
      /physics/.test(hit.title.toLowerCase()),
  );
  expect(titleHits.length).toBeGreaterThan(0);
  expect(hits.slice(0, titleHits.length)).toEqual(titleHits);
});

test("a hit's excerpt contains the word typed", () => {
  const [hit] = search(entries, "collision");
  expect(hit.excerpt.toLowerCase()).toContain("collision");
});

test("llms.txt lists all pages with their Markdown addresses", () => {
  const text = llmsText("https://example.test", "Summary.");
  const links = text.match(
    /^- \[.+\]\(https:\/\/example\.test\/docs\/.+\.md\)/gm,
  );
  expect(links?.length).toBe(docs.length);
  expect(docs.length).toBe(21);
});
