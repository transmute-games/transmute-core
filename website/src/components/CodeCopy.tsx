"use client";
import { useEffect, useState } from "react";
import { Check, Copy } from "lucide-react";

// The code's exact text is copied, not the rendered text. A browser that refuses
// the clipboard leaves the reader to select the code, with the message shown.
export function CodeCopy({ text, html }: { text: string; html: string }) {
  const [status, setStatus] = useState<"idle" | "copied" | "failed">("idle");
  useEffect(() => {
    if (status === "idle") return;
    const timer = setTimeout(() => setStatus("idle"), 2000);
    return () => clearTimeout(timer);
  }, [status]);
  return (
    <div className="code-frame">
      <div className="code-bar">
        <span role="status" className="code-status">
          {status === "copied" && "Copied"}
          {status === "failed" && "Select the code to copy it"}
        </span>
        <button
          type="button"
          className="code-copy"
          aria-label="Copy code"
          onClick={async () => {
            try {
              await navigator.clipboard.writeText(text);
              setStatus("copied");
            } catch {
              setStatus("failed");
            }
          }}
        >
          {status === "copied" ? <Check size={14} /> : <Copy size={14} />}
        </button>
      </div>
      <div dangerouslySetInnerHTML={{ __html: html }} />
    </div>
  );
}
