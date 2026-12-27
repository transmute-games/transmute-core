// Turns Markdown into the words a reader sees: links keep their text, code keeps
// its contents, and marks, list bullets and fences are dropped.
export function plainText(markdown: string) {
  return markdown
    .replace(/```mermaid[\s\S]*?```/g, " ")
    .replace(/^```.*$/gm, " ")
    .replace(/!\[[^\]]*\]\([^)]*\)/g, " ")
    .replace(/\[([^\]]+)\]\([^)]*\)/g, "$1")
    .replace(/`([^`]*)`/g, "$1")
    .replace(/^#{1,6}\s+/gm, "")
    .replace(/^\s*(?:[-*+]|\d+\.)\s+/gm, "")
    .replace(/^>\s?/gm, "")
    .replace(/\|/g, " ")
    .replace(/^\s*:?-{3,}:?\s*$/gm, " ")
    .replace(/\*\*?([^*\n]+)\*\*?/g, "$1")
    .replace(/(^|\W)_([^_\n]+)_(?=\W|$)/g, "$1$2")
    .replace(/<[^>]+>/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

// The first prose paragraph after the title, as plain text, for page descriptions.
export function firstParagraph(markdown: string) {
  const block = markdown
    .split(/\n\s*\n/)
    .map((part) => part.trim())
    .find((part) => part && !/^(#|```|\||<|>|[-*+] |\d+\. )/.test(part));
  return plainText(block ?? "").slice(0, 160);
}
