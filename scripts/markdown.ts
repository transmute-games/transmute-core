import { chromium } from "@playwright/test";
import { createHash } from "node:crypto";
import { mkdir, mkdtemp, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
// Label colors come from diagram-theme.json, which matches the docs' tokens.
import diagramThemes from "./diagram-theme.json";

export const diagramId = (source: string) =>
  createHash("sha256").update(source.trim()).digest("hex").slice(0, 16);
// Writes the light diagram to destination and the dark one beside it as -dark.svg.
export async function renderDiagram(source: string, destination: string) {
  await renderTheme(source, destination, diagramThemes.light);
  await renderTheme(
    source,
    destination.replace(/\.svg$/, "-dark.svg"),
    diagramThemes.dark,
  );
}

async function renderTheme(
  source: string,
  destination: string,
  variables: Record<string, string>,
) {
  const temp = await mkdtemp(join(tmpdir(), "transmute-diagram-"));
  try {
    await mkdir(destination.slice(0, destination.lastIndexOf("/")), {
      recursive: true,
    });
    await Bun.write(`${temp}/diagram.mmd`, source);
    await Bun.write(
      `${temp}/puppeteer.json`,
      JSON.stringify({
        executablePath: chromium.executablePath(),
        args: ["--no-sandbox"],
      }),
    );
    await Bun.write(
      `${temp}/mermaid.json`,
      JSON.stringify({ theme: "base", themeVariables: variables }),
    );
    const result = Bun.spawn(
      [
        "bunx",
        "--no-install",
        "mmdc",
        "-i",
        `${temp}/diagram.mmd`,
        "-o",
        destination,
        "-p",
        `${temp}/puppeteer.json`,
        "-c",
        `${temp}/mermaid.json`,
        "-b",
        "transparent",
      ],
      { stdout: "pipe", stderr: "pipe" },
    );
    const [code, error] = await Promise.all([
      result.exited,
      new Response(result.stderr).text(),
    ]);
    if (code) throw new Error(`Invalid Mermaid diagram:\n${source}\n${error}`);
    await sizeSvg(destination);
  } finally {
    await rm(temp, { recursive: true, force: true });
  }
}

// Mermaid sizes its SVG as width="100%", which gives the browser no height to
// reserve before the picture loads. The drawing's own size goes into the file,
// so the page reserves the right box and does not jump when the picture arrives.
async function sizeSvg(file: string) {
  const svg = await Bun.file(file).text();
  const tag = svg.match(/<svg\b[^>]*>/)?.[0];
  const viewBox = tag?.match(/viewBox="[-\d.]+ [-\d.]+ ([\d.]+) ([\d.]+)"/);
  if (!tag || !viewBox)
    throw new Error(`Mermaid wrote no viewBox for ${file}`);
  const sized = tag.replace(
    ' width="100%"',
    ` width="${viewBox[1]}" height="${viewBox[2]}"`,
  );
  if (sized === tag) throw new Error(`Mermaid wrote no width="100%" for ${file}`);
  await Bun.write(file, svg.replace(tag, sized));
}
