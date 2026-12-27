// Search over the sections written to search.json. A section matches when every
// word appears in its page title, heading or text; titles rank first, then
// headings, then text.
export type SearchEntry = {
  page: string;
  title: string;
  section: string;
  anchor: string;
  text: string;
};
export type Hit = SearchEntry & { excerpt: string };

export const words = (query: string) =>
  query.toLowerCase().split(/\s+/).filter(Boolean);

function excerptOf(text: string, found: string[]) {
  const lower = text.toLowerCase();
  const at = Math.min(
    ...found.map((word) => lower.indexOf(word)).filter((i) => i >= 0),
  );
  const start = Math.max(0, (Number.isFinite(at) ? at : 0) - 60);
  const end = Math.min(text.length, start + 200);
  return `${start > 0 ? "…" : ""}${text.slice(start, end)}${end < text.length ? "…" : ""}`;
}

export function search(entries: SearchEntry[], query: string, limit = 60) {
  const found = words(query);
  if (!found.length) return [] as Hit[];
  const matches = entries.flatMap((entry, order) => {
    const title = entry.title.toLowerCase();
    const heading = `${title} ${entry.section}`.toLowerCase();
    const all = `${heading} ${entry.text}`.toLowerCase();
    if (!found.every((word) => all.includes(word))) return [];
    const tier = found.every((word) => title.includes(word))
      ? 0
      : found.every((word) => heading.includes(word))
        ? 1
        : 2;
    return [{ entry, tier, order }];
  });
  return matches
    .sort((a, b) => a.tier - b.tier || a.order - b.order)
    .slice(0, limit)
    .map(({ entry }) => ({
      ...entry,
      excerpt: excerptOf(entry.text, found),
    }));
}
