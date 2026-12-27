# Website development

The website is a Next.js static export. Bun manages the workspace and runs tooling; Gradle remains responsible for Java builds.

## Develop

```bash
flox activate
bun install --frozen-lockfile
bunx playwright install chromium
bun scripts/build-docs.ts
bun run --cwd website dev
```

Open `http://localhost:3004`. Alternatively, use `flox services start website` after preparing docs.

## Content and assets

Edit the Markdown under `docs/`. `website/src/lib/docs.ts` maps files to routes. The build copies downloadable Markdown and renders Mermaid diagrams to SVG; no Mermaid runtime is shipped to visitors. Relative Markdown links resolve to website routes where available and GitHub otherwise.

The build also highlights code blocks with [Shiki](https://shiki.style), so no highlighter is shipped to visitors. Name the language after the opening fence, such as `java`, `python`, `javascript`, `typescript`, `c`, `bash` or `properties`; any [language Shiki bundles](https://shiki.style/languages) works. A block marked `text`, or with an unknown or missing language, shows as plain code. `website/src/lib/code-theme.json` maps syntax to the color variables that `website/src/styles/docs.css` sets for the dark and the light theme.

The build also writes `search.json`, one entry per section of each page, and `llms.txt`, which lists all pages with the Markdown addresses above. Both are generated into `website/public/` and are not committed. The search dialog loads `search.json` the first time it opens; if the file cannot load, it falls back to page titles and descriptions. Each page description is plain text taken from its first paragraph.

Mermaid diagrams are rendered twice, once with the light and once with the dark theme's colors (`-dark.svg` beside the light file), and the page shows the one that matches the reader's theme. Each diagram takes its own height: the build writes its size into the SVG, so the page reserves the right box before the picture loads.

Each code block has a copy button that copies the exact text of the block. The block itself scrolls and takes keyboard focus. Diagrams have no copy button.

Every page has a page menu above its title: copy the page as Markdown, view or download the Markdown, open the page's address in ChatGPT, Claude or Cursor, copy the link, or share it on X or LinkedIn. The menu closes with Escape or a click outside it. The outline marks the section in view; at 1,200 px and below it is a closed list under the page menu.

Keyboard shortcuts on documentation pages: `/` opens search, and the left and right arrows go to the previous and next page. They do nothing while a field, a code block, a dialog or an open menu has focus, or while a modifier key is held. A saved light theme is applied before the first paint.

Brand assets live in `assets/` and `website/public/`. The build copies shared assets from `assets/` to the public directory. The social image is a 1200 × 630 PNG; SVG is retained for editing. Run `bun scripts/generate-brand.ts` to regenerate both social images from the controller mark and the shared pixel-wave background in `assets/og-background.svg`. The background is kept separate from typography and decorative tiles so layout changes preserve its exact texture. Fonts are self-hosted with their license notices. No analytics, forms, or third-party tracking are included.

## Verify and preview

```bash
bash scripts/check.sh web
bun run --cwd website start
```

The Bellows `local` profile runs `scripts/check.sh web` as its `web` check, so a website change is verified there before merging.

The production export is `website/out/`. Browser tests use a separate static preview on port 3005 and check links, navigation, search, themes, code highlighting and copy, the page menu, the outline, keyboard shortcuts, diagrams, mobile reflow, and accessibility in both themes from 320 to 1,440 px with the menu open. The live development server can remain on port 3004.

## Hosting

Deploy `website/out/` to a static host that resolves clean paths to `.html` files and serves `404.html` for missing routes. Set `SITE_URL` to the real deployment origin at build time to generate canonical metadata, sitemap, and indexable robots rules. Without it, the build stays `noindex` and omits absolute social metadata. No production domain is assumed.

The exported site uses root-relative URLs. Hosting beneath a subdirectory requires configuring Next.js `basePath` and adapting public asset URLs before deployment.

The connected Vercel project uses `website/` as its root. `website/vercel.json` overrides legacy package-manager settings, installs the locked Bun workspace and Chromium for build-time diagrams, and publishes the static export with clean URLs. Enable access to files outside the root directory so the build can read shared docs and scripts. Configure `SITE_URL` for the production environment only; previews remain unindexed.

The Minicraft showcase uses the wordmark linked by the [game’s README](https://github.com/transmute-games/minicraft), sourced from the [Minicraft+ website](https://minicraftplus.github.io/Minicraft_logo.png) and stored locally as `website/public/minicraft-logo.webp`. It identifies the featured game; it is not a Transmute Core brand asset.
