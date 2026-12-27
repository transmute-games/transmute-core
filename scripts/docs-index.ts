import { docs, headingId } from "../website/src/lib/docs";
import { plainText } from "../website/src/lib/plain";
import type { SearchEntry } from "../website/src/lib/search";

// One entry per section: the page's introduction, then each "## " heading with
// the text under it. Code keeps its contents so identifiers can be found.
export function sectionEntries(slug: string, title: string, markdown: string) {
  const [intro, ...sections] = markdown.split(/^(?=## )/m);
  const entries: SearchEntry[] = [
    {
      page: slug,
      title,
      section: "",
      anchor: "",
      text: plainText(intro.replace(/^#\s.*$/m, "")),
    },
  ];
  for (const part of sections) {
    const [heading, ...body] = part.split("\n");
    const section = heading.replace(/^##\s+/, "").trim();
    entries.push({
      page: slug,
      title,
      section,
      anchor: headingId(section),
      text: plainText(body.join("\n")),
    });
  }
  return entries.filter((entry) => entry.text || entry.section);
}

export const searchIndex = (
  pages: { slug: string; title: string; markdown: string }[],
) =>
  pages.flatMap((page) => sectionEntries(page.slug, page.title, page.markdown));

// llms.txt lists every page with the Markdown address the site already serves.
export function llmsText(base: string, summary: string) {
  const lines = ["# Transmute Core", "", `> ${summary}`, ""];
  for (const group of new Set(docs.map((doc) => doc.group))) {
    lines.push(`## ${group}`, "");
    for (const doc of docs.filter((entry) => entry.group === group))
      lines.push(
        `- [${doc.title}](${base}/docs/${doc.file}): ${doc.description}`,
      );
    lines.push("");
  }
  return lines.join("\n");
}
