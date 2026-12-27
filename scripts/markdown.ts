import { chromium, type Page } from "@playwright/test";
import { createHash } from "node:crypto";
import { createRequire } from "node:module";
import { mkdir } from "node:fs/promises";
import { dirname } from "node:path";
// Label colors come from diagram-theme.json, which matches the docs' tokens.
import diagramThemes from "./diagram-theme.json";

// mermaid is a dependency of @mermaid-js/mermaid-cli, not of this package.
const requireFrom = createRequire(import.meta.url);
const mermaidScript = requireFrom.resolve("mermaid/dist/mermaid.min.js", {
  paths: [requireFrom.resolve("@mermaid-js/mermaid-cli/package.json")],
});

export const diagramId = (source: string) =>
  createHash("sha256").update(source.trim()).digest("hex").slice(0, 16);

// Renders every diagram in one browser, each in both themes, one after another.
// Each light file is written to its path and its dark file beside it as -dark.svg.
export async function renderDiagrams(
  diagrams: { source: string; light: string }[],
) {
  const browser = await chromium.launch();
  try {
    const page = await browser.newPage();
    page.setDefaultTimeout(120_000);
    await page.setContent('<div id="container"></div>');
    await page.addScriptTag({ path: mermaidScript });
    for (const { source, light } of diagrams) {
      await renderTheme(page, source, light, diagramThemes.light);
      await renderTheme(
        page,
        source,
        light.replace(/\.svg$/, "-dark.svg"),
        diagramThemes.dark,
      );
    }
  } finally {
    await browser.close();
  }
}

async function renderTheme(
  page: Page,
  source: string,
  destination: string,
  variables: Record<string, string>,
) {
  let svg: string;
  try {
    svg = await page.evaluate(
      async ({ source, variables }) => {
        const mermaid = (
          globalThis as unknown as {
            mermaid: {
              initialize(config: object): void;
              render(id: string, text: string): Promise<{ svg: string }>;
            };
          }
        ).mermaid;
        mermaid.initialize({
          startOnLoad: false,
          theme: "base",
          themeVariables: variables,
        });
        const { svg } = await mermaid.render("my-svg", source);
        const container = document.getElementById("container")!;
        container.innerHTML = svg;
        container.querySelector("svg")!.style.backgroundColor = "transparent";
        return container.innerHTML;
      },
      { source, variables },
    );
  } catch (error) {
    throw new Error(
      `Mermaid could not render this diagram:\n${source}\n${error}`,
    );
  }
  await mkdir(dirname(destination), { recursive: true });
  await Bun.write(destination, sizeSvg(svg));
}

// Mermaid sizes its SVG as width="100%", which gives the browser no height to
// reserve before the picture loads. The drawing's own size goes into the file,
// so the page reserves the right box and does not jump when the picture arrives.
function sizeSvg(svg: string) {
  const tag = svg.match(/<svg\b[^>]*>/)?.[0];
  const viewBox = tag?.match(/viewBox="[-\d.]+ [-\d.]+ ([\d.]+) ([\d.]+)"/);
  if (!tag || !viewBox) throw new Error("Mermaid wrote no viewBox");
  const sized = tag.replace(
    ' width="100%"',
    ` width="${viewBox[1]}" height="${viewBox[2]}"`,
  );
  if (sized === tag) throw new Error('Mermaid wrote no width="100%"');
  return svg.replace(tag, sized);
}
