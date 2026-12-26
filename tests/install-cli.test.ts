// Intent: install-cli.sh installs the highest cli-v release, whatever order GitHub
// lists releases in, and the CLI README's command for a specific version installs
// that version.
//
// The real installer runs in a temporary home. Only curl is a stand-in, so nothing
// is downloaded; it saves each file's address in place of the file, and fails for a
// release that is not listed.
import {
  afterEach,
  beforeEach,
  expect,
  setDefaultTimeout,
  test,
} from "bun:test";
import {
  chmodSync,
  existsSync,
  mkdtempSync,
  readFileSync,
  rmSync,
  writeFileSync,
} from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

// Every case starts Java several times, which is slow while other checks run.
setDefaultTimeout(30_000);

// The public list as GitHub returned it on 2026-12-25, first to last.
const listed = [
  "cli-v1.0.9",
  "cli-v1.0.8",
  "cli-v1.0.7",
  "cli-v1.0.6",
  "cli-v1.0.10",
  "cli-v1.0.5",
  "cli-v1.0.4",
  "cli-v1.0.3",
  "cli-v1.0.2",
  "cli-v1.0.1",
  "cli-v1.0.0",
];
const script = join(import.meta.dir, "../scripts/install-cli.sh");
const downloads =
  "https://github.com/transmute-games/transmute-core/releases/download";

const curl = `#!/usr/bin/env bun
import { readFileSync, writeFileSync } from "node:fs";
const args = process.argv.slice(2);
const url = new URL(args.find((arg) => arg.startsWith("https://")));
const { INSTALLER, LISTED, PAGE_SIZE, FAILED_PAGE, FAILED_STATUS } = process.env;
if (url.pathname.endsWith("/master/scripts/install-cli.sh")) {
  process.stdout.write(readFileSync(INSTALLER));
} else if (url.hostname === "api.github.com") {
  const page = Number(url.searchParams.get("page") ?? 1);
  if (page === Number(FAILED_PAGE)) {
    // Only with -f does curl fail on an HTTP error; otherwise it prints the reply.
    const strict = args.some((arg) => /^-[a-zA-Z]*f/.test(arg));
    if (strict && Number(FAILED_STATUS) >= 400) process.exit(22);
    console.log(JSON.stringify({ message: "API rate limit exceeded" }, null, 2));
  } else {
    const size = Number(PAGE_SIZE);
    const tags = LISTED.split(" ").slice((page - 1) * size, page * size);
    console.log(JSON.stringify(tags.map((tag) => ({ tag_name: tag, name: "Transmute CLI " + tag })), null, 2));
  }
} else {
  if (!LISTED.split(" ").includes(url.pathname.split("/").at(-2))) process.exit(22);
  writeFileSync(args[args.indexOf("-o") + 1], url.href);
}
`;

let home: string;

function install(reply: Record<string, string>, command = 'sh "$INSTALLER"') {
  const env: Record<string, string | undefined> = {
    ...process.env,
    HOME: home,
    PATH: `${home}:${process.env.PATH}`,
    INSTALLER: script,
    LISTED: listed.join(" "),
    ...reply,
  };
  delete env.TRANSMUTE_CLI_VERSION;
  const result = Bun.spawnSync(["sh", "-c", command], { env });
  return { code: result.exitCode, err: result.stderr.toString() };
}
const installed = (name: string) => join(home, ".local/bin", name);

beforeEach(() => {
  home = mkdtempSync(join(tmpdir(), "transmute-install-"));
  writeFileSync(join(home, "curl"), curl);
  chmodSync(join(home, "curl"), 0o755);
});
afterEach(() => rmSync(home, { recursive: true, force: true }));

for (const [place, size] of [
  ["below older ones", "100"],
  ["on a later page", "4"],
]) {
  test(`installs the highest version when it is listed ${place}`, () => {
    const result = install({ PAGE_SIZE: size });

    expect(result.code, result.err).toBe(0);
    for (const name of ["transmute-cli.jar", "transmute"]) {
      expect(readFileSync(installed(name), "utf8")).toBe(
        `${downloads}/cli-v1.0.10/${name}`,
      );
    }
  });
}

for (const [reply, status] of [
  ["an HTTP error", "403"],
  ["something other than releases", "200"],
]) {
  test(`installs nothing when a later page is ${reply}`, () => {
    const result = install({
      PAGE_SIZE: "4",
      FAILED_PAGE: "2",
      FAILED_STATUS: status,
    });

    expect(result.err).toContain("Could not determine latest version");
    expect(result.code).not.toBe(0);
    expect(existsSync(installed("transmute-cli.jar"))).toBe(false);
  });
}

test("the README's command for a specific version installs that version", () => {
  const readme = readFileSync(
    join(import.meta.dir, "../packages/java/transmute-cli/README.md"),
    "utf8",
  );
  const [, command = ""] =
    readme.match(
      /^### Install Specific Version$[^]*?^# Unix\/macOS\n([^]+?)\n\n/m,
    ) ?? [];
  const [, version] = command.match(/TRANSMUTE_CLI_VERSION=(\S+)/) ?? [];

  // With no list to read, an installer that missed the version cannot pass by
  // installing the newest one.
  const result = install({ FAILED_PAGE: "1", FAILED_STATUS: "403" }, command);

  expect(result.code, result.err).toBe(0);
  for (const name of ["transmute-cli.jar", "transmute"]) {
    expect(readFileSync(installed(name), "utf8")).toBe(
      `${downloads}/cli-v${version}/${name}`,
    );
  }
});
