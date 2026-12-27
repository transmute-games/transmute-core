import Image from "next/image";
import type { ComponentProps } from "react";
import { createHash } from "node:crypto";
import { readFile } from "node:fs/promises";
import path from "node:path";
import { bundledLanguages, codeToHtml } from "shiki";
import theme from "@/lib/code-theme.json";
import { CodeCopy } from "./CodeCopy";

// The docs build writes each diagram's size into its SVG (scripts/markdown.ts).
// The page reads it here so the box is the right height before the picture loads.
async function diagramSize(file: string) {
  const svg = await readFile(
    path.join(process.cwd(), "public/diagrams", file),
    "utf8",
  );
  const tag = svg.match(/<svg\b[^>]*>/)?.[0] ?? "";
  const width = Number(tag.match(/ width="([\d.]+)"/)?.[1]);
  const height = Number(tag.match(/ height="([\d.]+)"/)?.[1]);
  if (!width || !height)
    throw new Error(`${file} has no size; clear public/diagrams and rebuild`);
  return { width: Math.round(width), height: Math.round(height) };
}

export async function Code({ className, children }: ComponentProps<"code">) {
  const source = String(children ?? "");
  if (className === "language-mermaid") {
    const diagram = source.trim();
    const id = createHash("sha256").update(diagram).digest("hex").slice(0, 16);
    const alt = `Diagram: ${diagram.split("\n").slice(1).join("; ")}`;
    const light = await diagramSize(`${id}.svg`);
    const dark = await diagramSize(`${id}-dark.svg`);
    return (
      <figure className="diagram">
        <Image
          className="diagram-light"
          width={light.width}
          height={light.height}
          src={`/diagrams/${id}.svg`}
          alt={alt}
        />
        <Image
          className="diagram-dark"
          width={dark.width}
          height={dark.height}
          src={`/diagrams/${id}-dark.svg`}
          alt=""
          aria-hidden="true"
        />
        <details>
          <summary>Diagram source</summary>
          <pre>{diagram}</pre>
        </details>
      </figure>
    );
  }
  // Markdown ends each code block with a newline and has none in inline code.
  if (!source.endsWith("\n")) return <code>{children}</code>;
  const code = source.slice(0, -1);
  const language = className?.replace("language-", "").toLowerCase() ?? "";
  const html = await codeToHtml(code, {
    lang: Object.hasOwn(bundledLanguages, language) ? language : "text",
    theme,
    tabindex: 0,
  });
  return <CodeCopy text={code} html={html} />;
}
