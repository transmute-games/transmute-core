"use client";
import { useCallback, useEffect, useId, useRef, useState } from "react";
import Link from "next/link";
import { BookOpen, Code2, Search as SearchIcon, X } from "lucide-react";
import { docs, docUrl } from "@/lib/docs";
import { isQuiet } from "@/lib/keys";
import { search, words, type Hit, type SearchEntry } from "@/lib/search";

const categories = ["Everything", "Guides", "API", "Tutorials"] as const;
type Category = (typeof categories)[number];
const categoryOf = (group: string): Category =>
  group === "Engine API"
    ? "API"
    : group === "Tutorials"
      ? "Tutorials"
      : "Guides";
const groupOf = (page: string) => docs.find((doc) => doc.slug === page)?.group;

// Until search.json loads, or if it fails, page titles and descriptions still search.
const pageEntries: SearchEntry[] = docs.map((doc) => ({
  page: doc.slug,
  title: doc.title,
  section: "",
  anchor: "",
  text: `${doc.group} ${doc.description}`,
}));

// Marks each query word in the excerpt; the excerpt stays text, never HTML.
function marked(excerpt: string, query: string[]) {
  const pattern = new RegExp(
    `(${query.map((word) => word.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")).join("|")})`,
    "gi",
  );
  return excerpt
    .split(pattern)
    .map((part, index) => (index % 2 ? <mark key={index}>{part}</mark> : part));
}

export function Search({ shortcut = true }: { shortcut?: boolean }) {
  const id = useId();
  const dialog = useRef<HTMLDialogElement>(null);
  const input = useRef<HTMLInputElement>(null);
  const results = useRef<HTMLDivElement>(null);
  const [query, setQuery] = useState("");
  const [category, setCategory] = useState<Category>("Everything");
  const [entries, setEntries] = useState<SearchEntry[]>(pageEntries);
  const loading = useRef(false);
  const open = useCallback(() => {
    setQuery("");
    setCategory("Everything");
    dialog.current?.showModal();
    input.current?.focus();
    if (loading.current) return;
    loading.current = true;
    fetch("/search.json")
      .then((response) => {
        if (!response.ok) throw new Error(response.statusText);
        return response.json() as Promise<SearchEntry[]>;
      })
      .then(setEntries)
      .catch(() => setEntries(pageEntries));
  }, []);
  useEffect(() => {
    const onShortcut = (event: KeyboardEvent) => {
      const command =
        shortcut && (event.metaKey || event.ctrlKey) && event.key === "k";
      const slash = shortcut && event.key === "/" && !isQuiet(event);
      if (command || slash) {
        event.preventDefault();
        open();
      }
    };
    window.addEventListener("keydown", onShortcut);
    return () => window.removeEventListener("keydown", onShortcut);
  }, [shortcut, open]);
  const typed = query.trim();
  const hits: Hit[] = typed
    ? search(entries, typed)
    : docs.map((doc) => ({
        page: doc.slug,
        title: doc.title,
        section: "",
        anchor: "",
        text: doc.description,
        excerpt: doc.description,
      }));
  const matches = hits.filter(
    (hit) =>
      category === "Everything" ||
      categoryOf(groupOf(hit.page) ?? "") === category,
  );
  const queryWords = words(typed);
  return (
    <>
      <button
        className="search-trigger"
        onClick={open}
        aria-label="Search documentation"
        aria-haspopup="dialog"
      >
        <SearchIcon size={16} />
        <span>Search</span>
        <kbd>⌘ K</kbd>
      </button>
      <dialog
        className="search-dialog"
        ref={dialog}
        aria-labelledby={`${id}-title`}
        onClick={(event) => {
          if (event.target === dialog.current) dialog.current.close();
        }}
        onKeyDown={(event) => {
          if (
            !["ArrowDown", "ArrowUp"].includes(event.key) ||
            event.altKey ||
            event.metaKey ||
            event.ctrlKey
          )
            return;
          const links = Array.from(
            results.current?.querySelectorAll("a") ?? [],
          );
          if (!links.length) return;
          event.preventDefault();
          const index = links.indexOf(
            document.activeElement as HTMLAnchorElement,
          );
          const next =
            index < 0
              ? event.key === "ArrowDown"
                ? 0
                : links.length - 1
              : index + (event.key === "ArrowDown" ? 1 : -1);
          if (next < 0 || next >= links.length) input.current?.focus();
          else links[next].focus();
        }}
      >
        <div className="search-content">
          <div className="search-heading">
            <div>
              <p className="search-eyebrow">The Transmute library</p>
              <h2 id={`${id}-title`}>Find your next step.</h2>
            </div>
            <button
              className="search-close"
              aria-label="Close search"
              onClick={() => dialog.current?.close()}
            >
              <X size={24} />
            </button>
          </div>
          <label className="search-field">
            <SearchIcon size={24} aria-hidden="true" />
            <span className="sr-only">Search documentation</span>
            <input
              ref={input}
              autoFocus
              placeholder="Search guides, APIs, and tutorials…"
              value={query}
              onChange={(event) => {
                setQuery(event.target.value);
                results.current?.scrollTo(0, 0);
              }}
              onKeyDown={(event) => {
                if (event.key === "Enter" && !event.nativeEvent.isComposing)
                  results.current?.querySelector("a")?.click();
              }}
            />
          </label>
          <div
            className="search-filters"
            role="group"
            aria-label="Filter documentation"
          >
            {categories.map((item) => (
              <button
                key={item}
                aria-pressed={category === item}
                onClick={() => {
                  setCategory(item);
                  results.current?.scrollTo(0, 0);
                }}
              >
                {item}
              </button>
            ))}
          </div>
          <div className="search-summary">
            <span>{typed ? "Search results" : "Good places to start"}</span>
            <span role="status">
              {matches.length === 1 ? "1 result" : `${matches.length} results`}
            </span>
          </div>
          <div className="search-results" ref={results}>
            {matches.map((hit) => {
              const group = groupOf(hit.page) ?? "";
              const Icon = group === "Engine API" ? Code2 : BookOpen;
              const href =
                docUrl(hit.page) + (hit.anchor ? `#${hit.anchor}` : "");
              return (
                <Link
                  key={`${hit.page}#${hit.anchor}`}
                  href={href}
                  onClick={() => dialog.current?.close()}
                >
                  <span className="search-result-icon">
                    <Icon size={24} aria-hidden="true" />
                  </span>
                  <span className="search-result-copy">
                    <strong>
                      {hit.title}
                      {hit.section && <span> › {hit.section}</span>}
                    </strong>
                    <span>
                      {typed ? marked(hit.excerpt, queryWords) : hit.excerpt}
                    </span>
                  </span>
                  <small>{categoryOf(group)}</small>
                </Link>
              );
            })}
            {!matches.length && (
              <div className="search-empty">
                <BookOpen size={28} aria-hidden="true" />
                <h3>No matches yet.</h3>
                <p>Try a different term or explore all documentation.</p>
                <button
                  onClick={() => {
                    setQuery("");
                    setCategory("Everything");
                    input.current?.focus();
                  }}
                >
                  Clear search
                </button>
              </div>
            )}
          </div>
          <footer className="search-footer">
            <span>Your next game starts here.</span>
            <span>
              <kbd>↑</kbd> <kbd>↓</kbd> Move <kbd>↵</kbd> Open <kbd>esc</kbd>{" "}
              Close
            </span>
          </footer>
        </div>
      </dialog>
    </>
  );
}
