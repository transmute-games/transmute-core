import { docs, siteSummary } from "../website/src/lib/docs";
import { diagramId, renderDiagrams } from "./markdown";
import { llmsText, searchIndex } from "./docs-index";
import { resolve } from "node:path";

const root = resolve(import.meta.dir, "..");
for (const file of [
  "logo.svg",
  "favicon.svg",
  "og-image.svg",
  "og-image.png",
]) {
  await Bun.write(
    `${root}/website/public/${file}`,
    Bun.file(`${root}/assets/${file}`),
  );
}
const seen = new Set<string>();
const diagrams: { source: string; light: string }[] = [];
const pages: { slug: string; title: string; markdown: string }[] = [];
for (const doc of docs) {
  const markdown = await Bun.file(`${root}/docs/${doc.file}`).text();
  pages.push({ slug: doc.slug, title: doc.title, markdown });
  await Bun.write(`${root}/website/public/docs/${doc.file}`, markdown);
  for (const [, source] of markdown.matchAll(/```mermaid\s*\n([\s\S]*?)```/g)) {
    const id = diagramId(source);
    const light = `${root}/website/public/diagrams/${id}.svg`;
    const dark = light.replace(/\.svg$/, "-dark.svg");
    if (
      !seen.has(id) &&
      !((await Bun.file(light).exists()) && (await Bun.file(dark).exists()))
    )
      diagrams.push({ source, light });
    seen.add(id);
  }
}
await renderDiagrams(diagrams);
const entries = searchIndex(pages);
await Bun.write(`${root}/website/public/search.json`, JSON.stringify(entries));
await Bun.write(
  `${root}/website/public/llms.txt`,
  llmsText(process.env.SITE_URL?.replace(/\/$/, "") ?? "", siteSummary),
);
console.log(
  `Prepared ${docs.length} documents, ${entries.length} search sections and ${seen.size} diagrams`,
);
