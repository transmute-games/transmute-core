// True when a key press belongs to something else: a field being typed in, code,
// an open dialog or menu, or a modifier held. Page keys stay quiet then.
export function isQuiet(event: KeyboardEvent) {
  if (event.altKey || event.ctrlKey || event.metaKey) return true;
  const target = event.target;
  if (target instanceof HTMLElement) {
    if (target.isContentEditable) return true;
    if (["INPUT", "TEXTAREA", "SELECT"].includes(target.tagName)) return true;
    if (target.closest("pre, code")) return true;
  }
  return Boolean(
    document.querySelector(
      "dialog[open], [data-menu-open='true'], .docs-mobile-nav[open], .docs-toc-inline[open]",
    ),
  );
}
