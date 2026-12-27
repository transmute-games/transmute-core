import Image from "next/image";
import type { ComponentProps } from "react";
import { createHash } from "node:crypto";
import { bundledLanguages, codeToHtml } from "shiki";
import theme from "@/lib/code-theme.json";

export async function Code({ className, children }: ComponentProps<"code">) {
  const source = String(children ?? "");
  if (className === "language-mermaid") {
    const diagram = source.trim();
    const id = createHash("sha256").update(diagram).digest("hex").slice(0, 16);
    return (
      <figure className="diagram">
        <Image
          width={800}
          height={400}
          src={`/diagrams/${id}.svg`}
          alt={`Diagram: ${diagram.split("\n").slice(1).join("; ")}`}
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
  const language = className?.replace("language-", "").toLowerCase() ?? "";
  const html = await codeToHtml(source.slice(0, -1), {
    lang: Object.hasOwn(bundledLanguages, language) ? language : "text",
    theme,
    tabindex: false,
  });
  return <div dangerouslySetInnerHTML={{ __html: html }} />;
}
