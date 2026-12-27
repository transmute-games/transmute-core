"use client";
import { useEffect, useState } from "react";
import { Moon, Sun } from "lucide-react";

// The saved theme is applied before first paint by the script in DocsLayout, so
// this only syncs the icon and writes changes made by the reader.
export function ThemeToggle() {
  const [light, setLight] = useState(false);
  useEffect(() => {
    setLight(localStorage.getItem("docs-theme") === "light");
  }, []);
  return (
    <button
      aria-label="Toggle theme"
      onClick={() => {
        const next = !light;
        localStorage.setItem("docs-theme", next ? "light" : "dark");
        document
          .querySelector(".docs-shell")
          ?.setAttribute("data-theme", next ? "light" : "dark");
        setLight(next);
      }}
    >
      {light ? <Moon size={18} /> : <Sun size={18} />}
    </button>
  );
}
