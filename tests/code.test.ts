import { expect, test } from "bun:test";
import { readFileSync } from "node:fs";
import { createElement } from "../website/node_modules/react";
import { renderToReadableStream } from "../website/node_modules/react-dom/server";
import ReactMarkdown from "../website/node_modules/react-markdown";
import { Code } from "../website/src/components/Code";

// Intent: the docs' code is highlighted in every language the docs and examples use,
// and a code block with an unknown or missing language shows as plain code.
async function render(markdown: string) {
  const components = { code: Code };
  const stream = await renderToReadableStream(
    createElement(ReactMarkdown, { components }, markdown),
  );
  const html = await new Response(stream).text();
  return {
    html,
    text: html.replace(/<[^>]+>/g, ""),
    colors: new Map(
      [...html.matchAll(/<span style="color:var\(--([\w-]+)\)">([^<]+)</g)].map(
        ([, color, token]) => [token.trim(), color],
      ),
    ),
  };
}

const java = "examples/java/hello/src/main/java/games/example/hello";
for (const [language, file, expected] of [
  ["java", `${java}/HelloGame.java`, { public: "accent", void: "code-type" }],
  [
    "python",
    "examples/python/hello/hello.py",
    { class: "accent", to_pixel_int: "code-function" },
  ],
  [
    "javascript",
    "examples/javascript/hello/hello.js",
    { import: "accent", 40: "code-literal" },
  ],
  [
    "typescript",
    "examples/typescript/hello/hello.ts",
    { private: "accent", void: "code-type" },
  ],
  [
    "c",
    "packages/c/examples/hello_headless.c",
    { return: "accent", uint32_t: "code-type" },
  ],
  ["bash", "scripts/check.sh", { cd: "code-function", esac: "accent" }],
  [
    "properties",
    "examples/python/hello/gamespec.properties",
    { title: "accent" },
  ],
] as const) {
  test(`${language} code is highlighted`, async () => {
    const source = readFileSync(file, "utf8");
    const { colors } = await render(`\`\`\`${language}\n${source}\`\`\`\n`);
    for (const [token, color] of Object.entries(expected))
      expect(colors.get(token), token).toBe(color);
  });
}

for (const language of ["", "gamespec", "constructor"]) {
  test(`a code block marked "${language}" shows as plain code`, async () => {
    const code = "wait 5\n  press jump";
    const { html, text, colors } = await render(
      `\`\`\`${language}\n${code}\n\`\`\`\n`,
    );
    expect(html).toContain("<pre");
    expect(text).toBe(code);
    expect([...colors.values()].filter((color) => color !== "ink")).toEqual([]);
  });
}

// docs/api/world.md lists solid tiles this way; in .properties files only # and !
// start a comment, and only at the start of a line.
test("a semicolon in a .properties value does not fade the rest of it", async () => {
  const { colors } = await render("```properties\nworld.solid=5,7;6,7\n```\n");
  expect([...colors.values()]).not.toContain("muted");
});
