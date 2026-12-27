"use client";
import { useEffect, useState } from "react";

export type Heading = { id: string; text: string };

// Marks the last heading at the top of the window, or the last one at the page bottom. The rail
// shows it at wide widths; the inline list is a closed list under the page bar
// at 1,200 px and below.
export function OnPage({
  headings,
  variant,
}: {
  headings: Heading[];
  variant: "rail" | "inline";
}) {
  const [current, setCurrent] = useState(headings[0]?.id ?? "");
  useEffect(() => {
    const update = () => {
      let found = headings[0]?.id ?? "";
      for (const heading of headings) {
        const element = document.getElementById(heading.id);
        if (element && element.getBoundingClientRect().top <= 120)
          found = heading.id;
      }
      const atEnd =
        window.innerHeight + window.scrollY >=
        document.documentElement.scrollHeight - 4;
      if (atEnd && headings.length) found = headings[headings.length - 1].id;
      setCurrent(found);
    };
    update();
    window.addEventListener("scroll", update, { passive: true });
    return () => window.removeEventListener("scroll", update);
  }, [headings]);
  const links = headings.map((heading) => (
    <a
      href={`#${heading.id}`}
      key={heading.id}
      aria-current={current === heading.id ? "location" : undefined}
    >
      {heading.text}
    </a>
  ));
  if (variant === "inline")
    return (
      <details className="docs-toc-inline">
        <summary>On this page</summary>
        <nav aria-label="On this page">{links}</nav>
      </details>
    );
  return (
    <aside className="docs-toc" aria-label="On this page">
      <strong>On this page</strong>
      <nav aria-label="On this page sections">{links}</nav>
      <div className="doc-tools">
        <a href="#top">↑ &nbsp; Scroll to top</a>
      </div>
    </aside>
  );
}
