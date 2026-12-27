import { test, expect, type Page } from "@playwright/test";
import AxeBuilder from "@axe-core/playwright";
import { readFileSync } from "node:fs";
import { docs, docUrl } from "../website/src/lib/docs";

const fenced = (file: string) =>
  [
    ...readFileSync(`docs/${file}`, "utf8").matchAll(
      /^```(\S*).*\n([\s\S]*?)\n```$/gm,
    ),
  ]
    .filter(([, language]) => language !== "mermaid")
    .map(([, , code]) => code);

async function toggleTheme(page: Page, theme: "dark" | "light") {
  if ((await page.locator(".docs-shell").getAttribute("data-theme")) !== theme)
    await page.getByRole("button", { name: "Toggle theme" }).click();
  await expect(page.locator(".docs-shell")).toHaveAttribute(
    "data-theme",
    theme,
  );
}

// Intent: TRC-55 plan, feature 1. Each code block copies its exact text with a
// Copied message; diagrams have no copy button.
test("code blocks copy their exact text and diagrams have none", async ({
  page,
  context,
}) => {
  await context.grantPermissions(["clipboard-read", "clipboard-write"]);
  await page.goto(docUrl(""));
  const [expected] = fenced("GETTING_STARTED.md");
  const block = page.locator(".code-block").first();
  await block.getByRole("button", { name: "Copy code" }).click();
  await expect(block.getByRole("status")).toHaveText("Copied");
  expect(await page.evaluate(() => navigator.clipboard.readText())).toBe(
    expected,
  );
  await expect(block.getByRole("status")).toHaveText("", { timeout: 4000 });
  const diagramDoc = docs.find((doc) =>
    readFileSync(`docs/${doc.file}`, "utf8").includes("```mermaid"),
  );
  expect(diagramDoc).toBeDefined();
  await page.goto(docUrl(diagramDoc!.slug));
  await expect(page.locator(".diagram")).toHaveCount(
    readFileSync(`docs/${diagramDoc!.file}`, "utf8").split("```mermaid")
      .length - 1,
  );
  await expect(page.locator(".diagram .code-copy")).toHaveCount(0);
});

// Intent: TRC-55 plan, feature 6. llms.txt lists every page, and each Markdown
// address it links serves the page. A build with SITE_URL lists full addresses
// of the published site; asking the site under test for each path instead keeps
// a page missing from this build from passing because the published one has it.
test("llms.txt lists all 21 pages with addresses that serve", async ({
  request,
  baseURL,
}) => {
  const text = await (await request.get("/llms.txt")).text();
  const links = [...text.matchAll(/^- \[.+?\]\(([^)]+\.md)\)/gm)].map(
    (m) => m[1],
  );
  expect(links.length).toBe(21);
  for (const link of links) {
    const { pathname } = new URL(link, baseURL);
    expect((await request.get(pathname)).status(), link).toBe(200);
  }
});

// Intent: TRC-55 plan, feature 2. Search finds words in section text and opens
// the section it matched.
test("search opens the section where a word appears", async ({ page }) => {
  await page.goto(docUrl(""));
  await page.waitForLoadState("networkidle");
  await page.keyboard.press("/");
  const dialog = page.getByRole("dialog", { name: "Find your next step." });
  await expect(dialog).toBeVisible();
  await dialog
    .getByRole("textbox", { name: "Search documentation" })
    .fill("Body2D");
  await expect(dialog.getByRole("status")).toHaveText(/\d+ results?/);
  const first = dialog.locator(".search-results a").first();
  await expect(first.locator("mark").first()).toHaveText(/body2d/i);
  await first.click();
  await expect(page).toHaveURL(/#/);
});

// Intent: TRC-55 plan, feature 4. The page menu offers copy, Markdown, the chat
// links that send only the page's address, and share links; Escape and an
// outside click close it.
test("page menu offers its actions and closes with Escape and outside clicks", async ({
  page,
  context,
}) => {
  await context.grantPermissions(["clipboard-read", "clipboard-write"]);
  await page.goto(docUrl("api/game"));
  const toggle = page.getByRole("button", { name: "More page options" });
  await toggle.click();
  const menu = page.locator(".page-menu-panel");
  for (const name of [
    "View as Markdown",
    "Download Markdown",
    "ChatGPT",
    "Claude",
    "Cursor",
    "Copy link",
    "X",
    "LinkedIn",
  ])
    await expect(menu.getByText(name, { exact: false }).first()).toBeVisible();
  const pageUrl = page.url();
  await expect(menu.getByRole("link", { name: /ChatGPT/ })).toHaveAttribute(
    "href",
    `https://chatgpt.com/?q=${encodeURIComponent(pageUrl)}`,
  );
  await page.keyboard.press("Escape");
  await expect(menu).toHaveCount(0);
  await expect(toggle).toBeFocused();
  await toggle.click();
  await page.mouse.click(5, 500);
  await expect(menu).toHaveCount(0);
  await page.getByRole("button", { name: "Copy page" }).click();
  await expect(
    page.getByRole("status").filter({ hasText: /Copied page/ }),
  ).toBeVisible();
  expect(await page.evaluate(() => navigator.clipboard.readText())).toMatch(
    /^#/,
  );
});

// Intent: TRC-55 plan, feature 3. The outline marks the section in view at wide
// widths, and is a closed list under the page menu at 1,200 px and below.
test("outline marks the current section and is a closed list on narrow screens", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto(docUrl("api/game"));
  const rail = page.getByRole("complementary", { name: "On this page" });
  const ids = await page
    .locator("main h2")
    .evaluateAll((elements) => elements.map((element) => element.id));
  const middle = ids[Math.floor(ids.length / 2)];
  await page.evaluate(
    (id) => document.getElementById(id)!.scrollIntoView(),
    middle,
  );
  await expect(rail.locator(`a[href="#${middle}"]`)).toHaveAttribute(
    "aria-current",
    "location",
  );
  await page.evaluate(() =>
    window.scrollTo(0, document.documentElement.scrollHeight),
  );
  await expect(
    rail.locator(`a[href="#${ids[ids.length - 1]}"]`),
  ).toHaveAttribute("aria-current", "location");
  await page.setViewportSize({ width: 390, height: 844 });
  const inline = page.locator("details.docs-toc-inline");
  await expect(inline).toBeVisible();
  await expect(inline).not.toHaveAttribute("open", /.*/);
  await inline.locator("summary").click();
  await expect(inline.getByRole("link").first()).toBeVisible();
});

// Intent: TRC-55 plan, keys. Arrows change page, and stay quiet in fields, code,
// dialogs and with a modifier held.
test("arrow keys change page only when no field, code, dialog or modifier is involved", async ({
  page,
}) => {
  await page.goto(docUrl(""));
  await page.waitForLoadState("networkidle");
  await page.keyboard.press("ArrowRight");
  await expect(page).toHaveURL(new RegExp(`${docUrl(docs[1].slug)}$`));
  await page.keyboard.press("ArrowLeft");
  await expect(page).toHaveURL(new RegExp(`${docUrl("")}$`));
  await page.keyboard.press("Alt+ArrowRight");
  await expect(page).toHaveURL(new RegExp(`${docUrl("")}$`));
  await page.keyboard.press("/");
  const input = page
    .getByRole("dialog")
    .getByRole("textbox", { name: "Search documentation" });
  await input.fill("/");
  await page.keyboard.press("ArrowRight");
  await expect(page).toHaveURL(new RegExp(`${docUrl("")}$`));
  await expect(input).toHaveValue("/");
  await page.keyboard.press("Escape");
  await page.locator(".code-block pre").first().focus();
  await page.keyboard.press("ArrowRight");
  await expect(page).toHaveURL(new RegExp(`${docUrl("")}$`));
});

// Intent: TRC-55 plan, fixes. A saved light theme is applied before the page's
// scripts run, so the page never starts dark.
test("a saved light theme is applied before the page scripts run", async ({
  page,
}) => {
  await page.addInitScript(() => {
    localStorage.setItem("docs-theme", "light");
    document.addEventListener("DOMContentLoaded", () => {
      (window as unknown as { early: string | null }).early =
        document.querySelector(".docs-shell")?.getAttribute("data-theme") ??
        null;
    });
  });
  await page.goto(docUrl(""));
  expect(
    await page.evaluate(() => (window as unknown as { early: string }).early),
  ).toBe("light");
});

// Intent: TRC-55 plan, fixes. Diagrams follow the theme and take their own height.
test("diagrams follow the theme and take their own height", async ({
  page,
}) => {
  const diagramDoc = docs.find((doc) =>
    readFileSync(`docs/${doc.file}`, "utf8").includes("```mermaid"),
  )!;
  await page.goto(docUrl(diagramDoc.slug));
  const figure = page.locator(".diagram").first();
  await toggleTheme(page, "dark");
  await expect(figure.locator(".diagram-dark")).toBeVisible();
  await expect(figure.locator(".diagram-light")).toBeHidden();
  const dark = await figure.locator(".diagram-dark").boundingBox();
  await toggleTheme(page, "light");
  await expect(figure.locator(".diagram-light")).toBeVisible();
  await expect(figure.locator(".diagram-dark")).toBeHidden();
  const light = await figure.locator(".diagram-light").boundingBox();
  expect(light!.height).toBeGreaterThan(40);
  expect(Math.abs(light!.height - dark!.height)).toBeLessThan(2);
});

// Intent: TRC-55 plan, accessibility. Every width from 320 to 1,440 px in both
// themes, with the page menu open, has no overflow and no WCAG A/AA violations.
for (const width of [320, 768, 1200, 1440]) {
  for (const theme of ["dark", "light"] as const) {
    test(`page menu is accessible at ${width}px in the ${theme} theme`, async ({
      page,
    }) => {
      await page.setViewportSize({ width, height: 900 });
      await page.goto(docUrl("api/game"));
      await toggleTheme(page, theme);
      await page.getByRole("button", { name: "More page options" }).click();
      await expect(page.locator(".page-menu-panel")).toBeVisible();
      expect(
        await page.evaluate(
          () => document.documentElement.scrollWidth <= window.innerWidth,
        ),
      ).toBe(true);
      const results = await new AxeBuilder({ page })
        .withTags(["wcag2a", "wcag2aa", "wcag21aa"])
        .analyze();
      expect(results.violations).toEqual([]);
    });
  }
}
