"use client";
import { useEffect, useId, useRef, useState } from "react";
import { ChevronDown, Copy, Download, FileText, Link2 } from "lucide-react";

// The chat links send only the page's address, never its text.
const chats = {
  ChatGPT: "https://chatgpt.com/?q=",
  Claude: "https://claude.ai/new?q=",
  Cursor: "https://cursor.com/link/prompt?text=",
};

export function PageMenu({ file, title }: { file: string; title: string }) {
  const id = useId();
  const root = useRef<HTMLDivElement>(null);
  const [open, setOpen] = useState(false);
  const [url, setUrl] = useState("");
  const [status, setStatus] = useState("");
  const markdown = `/docs/${file}`;

  useEffect(() => {
    if (!open) return;
    const onPointer = (event: PointerEvent) => {
      if (!root.current?.contains(event.target as Node)) setOpen(false);
    };
    document.addEventListener("pointerdown", onPointer);
    return () => document.removeEventListener("pointerdown", onPointer);
  }, [open]);

  const show = (next: boolean) => {
    setUrl(window.location.href);
    setOpen(next);
  };
  const copy = async (text: string, done: string, fallback: string) => {
    try {
      await navigator.clipboard.writeText(text);
      setStatus(done);
    } catch {
      setStatus(fallback);
    }
  };
  const copyPage = () =>
    fetch(markdown)
      .then((response) => response.text())
      .then((text) =>
        copy(text, "Copied page", "Copy unavailable — use View as Markdown"),
      )
      .catch(() => setStatus("Copy unavailable — use View as Markdown"));
  const share = encodeURIComponent(url);
  const shareTitle = encodeURIComponent(`${title} · Transmute Core`);

  return (
    <div
      className="page-menu"
      ref={root}
      data-menu-open={open ? "true" : undefined}
      onKeyDown={(event) => {
        if (event.key === "Escape" && open) {
          event.stopPropagation();
          setOpen(false);
          root.current
            ?.querySelector<HTMLButtonElement>(".page-menu-toggle")
            ?.focus();
        }
      }}
    >
      <div className="page-menu-split">
        <button type="button" className="page-menu-copy" onClick={copyPage}>
          <Copy size={14} aria-hidden="true" />
          Copy page
        </button>
        <button
          type="button"
          className="page-menu-toggle"
          aria-label="More page options"
          aria-expanded={open}
          aria-controls={id}
          onClick={() => (open ? setOpen(false) : show(true))}
        >
          <ChevronDown size={14} aria-hidden="true" />
        </button>
      </div>
      <span role="status" className="page-menu-status">
        {status}
      </span>
      {open && (
        <div className="page-menu-panel" id={id}>
          <ul>
            <li>
              <a href={markdown} onClick={() => setOpen(false)}>
                <FileText size={14} aria-hidden="true" /> View as Markdown
              </a>
            </li>
            <li>
              <a href={markdown} download onClick={() => setOpen(false)}>
                <Download size={14} aria-hidden="true" /> Download Markdown
              </a>
            </li>
          </ul>
          <p className="page-menu-group">Open in chat</p>
          <ul>
            {Object.entries(chats).map(([name, base]) => (
              <li key={name}>
                <a
                  href={base + encodeURIComponent(url)}
                  target="_blank"
                  rel="noopener noreferrer"
                >
                  {name} <span aria-hidden="true">↗</span>
                  <span className="sr-only"> (opens in a new tab)</span>
                </a>
              </li>
            ))}
          </ul>
          <p className="page-menu-group">Share</p>
          <ul>
            <li>
              <button
                type="button"
                onClick={() =>
                  copy(
                    url,
                    "Copied link",
                    "Copy unavailable — select the address bar",
                  )
                }
              >
                <Link2 size={14} aria-hidden="true" /> Copy link
              </button>
            </li>
            <li>
              <a
                href={`https://x.com/intent/post?url=${share}&text=${shareTitle}`}
                target="_blank"
                rel="noopener noreferrer"
              >
                X <span aria-hidden="true">↗</span>
                <span className="sr-only"> (opens in a new tab)</span>
              </a>
            </li>
            <li>
              <a
                href={`https://www.linkedin.com/sharing/share-offer/?url=${share}`}
                target="_blank"
                rel="noopener noreferrer"
              >
                LinkedIn <span aria-hidden="true">↗</span>
                <span className="sr-only"> (opens in a new tab)</span>
              </a>
            </li>
          </ul>
        </div>
      )}
    </div>
  );
}
