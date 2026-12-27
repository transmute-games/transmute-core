import Link from "next/link";
import { Brand } from "./Brand";
import { Search } from "./Search";
import { ThemeToggle } from "./DocsTools";
import { PageMenu } from "./PageMenu";
import { OnPage } from "./OnPage";
import { DocsKeys } from "./DocsKeys";
import { docs, docUrl, repo, headingId } from "@/lib/docs";
import { plainText } from "@/lib/plain";

// Runs before the first paint, so a saved light theme never flashes dark.
const themeScript = `try{if(localStorage.getItem("docs-theme")==="light")document.currentScript.parentElement.setAttribute("data-theme","light")}catch(e){}`;

export function DocsLayout({
  children,
  slug,
  markdown,
}: {
  children: React.ReactNode;
  slug: string;
  markdown: string;
}) {
  const headings = [...markdown.matchAll(/^## (.+)$/gm)].map((match) => ({
    id: headingId(match[1]),
    text: plainText(match[1]),
  }));
  const index = docs.findIndex((doc) => doc.slug === slug);
  const previous = index > 0 ? docUrl(docs[index - 1].slug) : undefined;
  const next =
    index < docs.length - 1 ? docUrl(docs[index + 1].slug) : undefined;
  const navigation = (
    <>
      {Array.from(new Set(docs.map((doc) => doc.group))).map((group) => (
        <div key={group}>
          <p className="sidebar-label">{group}</p>
          {docs
            .filter((doc) => doc.group === group)
            .map((doc) => (
              <Link
                href={docUrl(doc.slug)}
                key={doc.slug}
                aria-current={slug === doc.slug ? "page" : undefined}
              >
                {doc.title}
                {doc.group === "Engine API" && doc.slug !== "api" && (
                  <small>JAVA</small>
                )}
              </Link>
            ))}
        </div>
      ))}
    </>
  );
  return (
    <div className="docs-shell" data-theme="dark">
      <script dangerouslySetInnerHTML={{ __html: themeScript }} />
      <DocsKeys previous={previous} next={next} />
      <a className="skip" href="#main">
        Skip to content
      </a>
      <header className="docs-header">
        <Brand />
        <nav aria-label="Sections">
          <Link href="/docs" aria-current={!slug ? "page" : undefined}>
            Docs
          </Link>
          <Link
            href="/docs/api"
            aria-current={slug.startsWith("api") ? "page" : undefined}
          >
            API reference
          </Link>
          <Link
            href="/docs/examples"
            aria-current={slug === "examples" ? "page" : undefined}
          >
            Examples
          </Link>
        </nav>
        <div className="docs-controls">
          <Search />
          <ThemeToggle />
        </div>
      </header>
      <div className="docs-grid">
        <aside className="docs-sidebar" aria-label="Primary">
          {navigation}
        </aside>
        <div className="docs-center">
          <details className="docs-mobile-nav">
            <summary>Browse documentation</summary>
            <nav aria-label="Documentation sections">{navigation}</nav>
          </details>
          <main id="main" className="prose">
            <PageMenu file={docs[index].file} title={docs[index].title} />
            <OnPage headings={headings} variant="inline" />
            {children}
          </main>
          <nav className="doc-pagination" aria-label="Pagination">
            {previous && (
              <Link href={previous}>
                <small>Previous</small>
                {docs[index - 1].title}
              </Link>
            )}
            {next && (
              <Link href={next}>
                <small>Next</small>
                {docs[index + 1].title}
              </Link>
            )}
          </nav>
          <p className="doc-source">
            <a href={`${repo}/blob/master/docs/${docs[index].file}`}>
              Edit this page on GitHub
            </a>
          </p>
        </div>
        <OnPage headings={headings} variant="rail" />
      </div>
    </div>
  );
}
