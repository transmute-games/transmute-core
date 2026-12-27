"use client";
import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { isQuiet } from "@/lib/keys";

// Left and right arrows move to the previous and next page. Shift is held out
// too, since it extends a selection.
export function DocsKeys({
  previous,
  next,
}: {
  previous?: string;
  next?: string;
}) {
  const router = useRouter();
  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if (event.key !== "ArrowLeft" && event.key !== "ArrowRight") return;
      if (event.shiftKey || isQuiet(event)) return;
      const href = event.key === "ArrowLeft" ? previous : next;
      if (!href) return;
      event.preventDefault();
      router.push(href);
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [previous, next, router]);
  return null;
}
