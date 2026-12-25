// Intent: one local command publishes the CLI in place of the hosted release
// workflows. It refuses a changed or outdated master, releases only for engine,
// CLI, contract, Gradle wrapper or LICENSE changes (the maintainer chose to count
// the last two), keeps the five files the installers download, and a stopped run
// leaves no tag behind and can be run again.
//
// The real script runs against real git repositories. Only the tools that reach
// GitHub, run the merge check or compile are stand-ins, so nothing is published.
import {
  afterEach,
  beforeEach,
  expect,
  setDefaultTimeout,
  test,
} from "bun:test";
import { createHash } from "node:crypto";
import {
  appendFileSync,
  chmodSync,
  copyFileSync,
  existsSync,
  mkdirSync,
  mkdtempSync,
  readdirSync,
  readFileSync,
  realpathSync,
  rmSync,
  writeFileSync,
} from "node:fs";
import { tmpdir } from "node:os";
import { dirname, join } from "node:path";

// Every case builds its own repositories and runs dozens of git processes.
setDefaultTimeout(30_000);

const source = join(import.meta.dir, "..");
const copied = [
  "scripts/release.sh",
  ".gitignore",
  "LICENSE",
  "packages/java/transmute-cli/bin/transmute",
  "packages/java/transmute-cli/bin/transmute.bat",
];
const released = ["cli-v1.0.10", "cli-v1.0.9"];

const standIns: Record<string, string> = {
  bellows: `#!/bin/sh
echo "bellows $*" >> "$STUB/calls"
if [ -e "$STUB/during-verify" ]; then . "$STUB/during-verify"; fi
test ! -e "$STUB/fail-verify"
`,
  flox: `#!/bin/sh\nshift 2\nexec "$@"\n`,
  // The stand-in jar is a text file holding the version it was built as.
  java: `#!/bin/sh\necho "Transmute CLI v$(cat "$2")"\necho "Transmute Core Engine v1.0.0"\n`,
  // As GitHub does, the tag appears on origin only when the release is published.
  gh: `#!/usr/bin/env bun
import { copyFileSync, existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { basename } from "node:path";
const stub = process.env.STUB;
const state = stub + "/releases.json";
const releases = existsSync(state) ? JSON.parse(readFileSync(state, "utf8")) : {};
const args = process.argv.slice(2);
const option = (name) => args[args.indexOf(name) + 1];
if (args[1] === "list") {
  const tag = option("--jq").split('"')[1];
  if (tag in releases) console.log(String(releases[tag].draft ?? false));
} else {
  const tag = args[2];
  if (existsSync(stub + "/fail-create") || tag in releases) process.exit(1);
  const assets = args.filter((arg) => arg.startsWith("dist-release/"));
  mkdirSync(stub + "/assets/" + tag, { recursive: true });
  for (const path of assets) copyFileSync(path, stub + "/assets/" + tag + "/" + basename(path));
  Bun.spawnSync(["git", "-C", process.env.ORIGIN, "tag", "--no-sign", tag, option("--target")]);
  releases[tag] = { target: option("--target") };
  writeFileSync(state, JSON.stringify(releases));
}
`,
};
const gradlew = `#!/bin/sh
echo "gradlew $*" >> "$STUB/calls"
test ! -e "$STUB/fail-build" || exit 1
for arg; do case "$arg" in -PreleaseVersion=*) version="\${arg#*=}" ;; esac; done
libs=packages/java/transmute-cli/build/libs
mkdir -p "$libs"
if [ -e "$STUB/built-version" ]; then built="$(cat "$STUB/built-version")"; else built="$version"; fi
printf %s "$built" > "$libs/transmute-cli-$version-all.jar"
`;

let base: string, work: string, origin: string, stub: string;
let env: Record<string, string>;

function run(command: string[], cwd = work) {
  const result = Bun.spawnSync(command, { cwd, env });
  return {
    code: result.exitCode,
    out: result.stdout.toString(),
    err: result.stderr.toString(),
  };
}
function git(...args: string[]) {
  const result = run(["git", ...args]);
  if (result.code !== 0) throw new Error(result.err);
  return result.out.trim();
}
function write(path: string, text: string) {
  mkdirSync(dirname(join(work, path)), { recursive: true });
  writeFileSync(join(work, path), text);
}
function commit(path: string) {
  write(path, `${path}\n`);
  git("add", "-A");
  git("commit", "-qm", path);
}
function push() {
  git("push", "-q", "origin", "HEAD:master");
}
const release = () => run(["bash", "scripts/release.sh"]);
const originTags = () =>
  git("ls-remote", "--tags", "--refs", "origin")
    .split("\n")
    .map((line) => line.split("refs/tags/")[1])
    .sort();

function expectStopped(result: ReturnType<typeof run>, reason: string) {
  expect(result.err).toContain(reason);
  expect(result.code).not.toBe(0);
  expect(originTags()).toEqual(released);
  expect(git("tag").split("\n").sort()).toEqual(released);
  expect(existsSync(join(stub, "releases.json"))).toBe(false);
}

beforeEach(() => {
  base = realpathSync(mkdtempSync(join(tmpdir(), "transmute-release-")));
  [work, origin, stub] = ["work", "origin.git", "stub"].map((name) =>
    join(base, name),
  );
  mkdirSync(stub);
  for (const [name, body] of Object.entries(standIns)) {
    writeFileSync(join(stub, name), body);
    chmodSync(join(stub, name), 0o755);
  }
  writeFileSync(join(base, "gitconfig"), "");
  env = {
    // A commit hook exports GIT_DIR and GIT_INDEX_FILE, which would point every git
    // command below at the repository being committed instead of the temporary ones.
    ...(Object.fromEntries(
      Object.entries(process.env).filter(([name]) => !name.startsWith("GIT_")),
    ) as Record<string, string>),
    STUB: stub,
    ORIGIN: origin,
    PATH: `${stub}:${process.env.PATH}`,
    GIT_CONFIG_GLOBAL: join(base, "gitconfig"),
    GIT_CONFIG_NOSYSTEM: "1",
    GIT_AUTHOR_NAME: "t",
    GIT_AUTHOR_EMAIL: "t@example.invalid",
    GIT_COMMITTER_NAME: "t",
    GIT_COMMITTER_EMAIL: "t@example.invalid",
  };
  run(["git", "init", "-q", "--bare", "-b", "master", origin], base);
  run(["git", "clone", "-q", origin, work], base);
  for (const path of copied) {
    mkdirSync(dirname(join(work, path)), { recursive: true });
    copyFileSync(join(source, path), join(work, path));
  }
  write("gradlew", gradlew);
  chmodSync(join(work, "gradlew"), 0o755);
  commit("packages/first");
  git("tag", "--no-sign", "cli-v1.0.9");
  commit("packages/second");
  git("tag", "--no-sign", "cli-v1.0.10");
  git("push", "-q", "--tags", "origin", "HEAD:master");
  commit("contracts/gamespec.md");
  push();
});
afterEach(() => rmSync(base, { recursive: true, force: true }));

test("publishes the next version's five files from master's head", () => {
  const result = release();

  expect(result.code, result.err).toBe(0);
  expect(originTags()).toEqual([...released, "cli-v1.0.11"].sort());
  expect(
    git("ls-remote", "origin", "refs/tags/cli-v1.0.11").split("\t")[0],
  ).toBe(git("rev-parse", "HEAD"));
  expect(readFileSync(join(stub, "calls"), "utf8")).toBe(
    "bellows verify --repository transmute-games/transmute-core --base origin/master --head HEAD --mode head --profile local\n" +
      "gradlew clean :transmute-cli:test :transmute-cli:fatJar -PreleaseVersion=1.0.11\n",
  );
  const assets = join(stub, "assets/cli-v1.0.11");
  const names = ["LICENSE", "transmute", "transmute-cli.jar", "transmute.bat"];
  expect(readdirSync(assets).sort()).toEqual([
    "LICENSE",
    "SHA256SUMS",
    ...names.slice(1),
  ]);
  expect(readFileSync(join(assets, "transmute-cli.jar"), "utf8")).toBe(
    "1.0.11",
  );
  const sums = names.map((name) => {
    const bytes = readFileSync(join(assets, name));
    return `${createHash("sha256").update(bytes).digest("hex")}  ./${name}\n`;
  });
  expect(readFileSync(join(assets, "SHA256SUMS"), "utf8")).toBe(sums.join(""));
  expect(result.out).toContain("release: cli-v1.0.11 at ");
  expect(result.out).toContain(sums.join(""));
  expect(git("status", "--porcelain")).toBe("");
});

test("refuses local changes", () => {
  write("packages/second", "edited\n");
  expectStopped(release(), "local changes");
});

test("refuses a commit that origin's master does not have", () => {
  commit("packages/unpushed");
  expectStopped(release(), "origin/master");
});

test("refuses a copy that is behind origin's master", () => {
  commit("packages/newer");
  push();
  git("reset", "-q", "--hard", "HEAD~1");
  git("update-ref", "refs/remotes/origin/master", "HEAD");
  expectStopped(release(), "origin/master");
});

test("stops when only other files changed since the last release", () => {
  git("tag", "--no-sign", "cli-v1.0.11");
  git("push", "-q", "origin", "cli-v1.0.11");
  commit("docs/notes.md");
  push();

  const result = release();

  expect(result.err).toContain(
    "nothing that calls for a release changed since cli-v1.0.11",
  );
  expect(result.code).not.toBe(0);
  expect(originTags()).toEqual([...released, "cli-v1.0.11"].sort());
  expect(existsSync(join(stub, "calls"))).toBe(false);
});

for (const path of [
  "gradlew",
  "gradlew.bat",
  "gradle/wrapper/gradle-wrapper.properties",
  "LICENSE",
]) {
  test(`releases a change to ${path} alone`, () => {
    git("tag", "--no-sign", "cli-v1.0.11");
    git("push", "-q", "origin", "cli-v1.0.11");
    mkdirSync(dirname(join(work, path)), { recursive: true });
    // Appended, so the stand-in gradlew still builds.
    appendFileSync(join(work, path), "# updated\n");
    git("add", "-A");
    git("commit", "-qm", path);
    push();

    const result = release();

    expect(result.code, result.err).toBe(0);
    expect(originTags()).toEqual(
      [...released, "cli-v1.0.11", "cli-v1.0.12"].sort(),
    );
  });
}

for (const [step, failure, reason] of [
  ["check", "fail-verify", ""],
  ["build", "fail-build", ""],
  ["publish", "fail-create", "cli-v1.0.11 was not published"],
]) {
  test(`a run stopped at the ${step} leaves no tag and can be run again`, () => {
    writeFileSync(join(stub, failure), "");
    expectStopped(release(), reason);

    rmSync(join(stub, failure));
    const again = release();

    expect(again.code).toBe(0);
    expect(originTags()).toEqual([...released, "cli-v1.0.11"].sort());
  });
}

test("refuses a jar that reports another version", () => {
  writeFileSync(join(stub, "built-version"), "1.0.1");
  expectStopped(release(), "does not report version 1.0.11");
});

test("refuses files changed while the checks ran", () => {
  writeFileSync(join(stub, "during-verify"), "echo edited > packages/second\n");
  expectStopped(release(), "local changes");
});

test("refuses a tag that appeared on another commit during the run", () => {
  writeFileSync(
    join(stub, "during-verify"),
    'git -C "$ORIGIN" tag --no-sign cli-v1.0.11 master~1\n',
  );

  const result = release();

  expect(result.err).toContain("cli-v1.0.11 now names another commit");
  expect(result.code).not.toBe(0);
  expect(existsSync(join(stub, "releases.json"))).toBe(false);
});

test("releases the tag that master's head already carries", () => {
  git("tag", "--no-sign", "cli-v1.1.0");
  git("push", "-q", "origin", "cli-v1.1.0");

  const result = release();

  expect(result.code).toBe(0);
  expect(originTags()).toEqual([...released, "cli-v1.1.0"].sort());
  expect(
    readFileSync(join(stub, "assets/cli-v1.1.0/transmute-cli.jar"), "utf8"),
  ).toBe("1.1.0");
});

test("does not release the same head twice", () => {
  expect(release().code).toBe(0);
  rmSync(join(stub, "calls"));

  const result = release();

  expect(result.code).toBe(0);
  expect(result.out).toContain("already released as cli-v1.0.11");
  expect(existsSync(join(stub, "calls"))).toBe(false);
});

test("stops at an unfinished draft", () => {
  writeFileSync(join(stub, "releases.json"), '{"cli-v1.0.11":{"draft":true}}');

  const result = release();

  expect(result.err).toContain("cli-v1.0.11 has an unfinished draft");
  expect(result.code).not.toBe(0);
  expect(originTags()).toEqual(released);
});
