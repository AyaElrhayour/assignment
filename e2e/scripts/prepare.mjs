import { execFileSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, readdirSync, rmSync, statSync, writeFileSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { BASE_CATALOG, PROBE_CATALOG, PROBE_OUT, PROBE_REVIEW, REPO, TMP } from "../support/paths.mjs";
import { probeFieldsFor } from "../support/probe.mjs";

const e2eDir = resolve(dirname(fileURLToPath(import.meta.url)), "..");
const backend = join(e2eDir, "..", "backend");
const jar = join(backend, "target", "case-intake.jar");

function newestMtime(path) {
  const stat = statSync(path);
  if (!stat.isDirectory()) return stat.mtimeMs;
  return readdirSync(path).reduce((newest, name) => Math.max(newest, newestMtime(join(path, name))), 0);
}

function jarIsStale() {
  if (!existsSync(jar)) return true;
  const sources = Math.max(newestMtime(join(backend, "src", "main")), newestMtime(join(backend, "pom.xml")));
  return sources > statSync(jar).mtimeMs;
}

function fail(message, error) {
  console.error(message);
  if (error?.stdout) console.error(error.stdout.toString());
  if (error?.stderr) console.error(error.stderr.toString());
  process.exit(1);
}

if (jarIsStale()) {
  console.log("Building the backend jar...");
  try {
    execFileSync("./mvnw", ["-q", "-DskipTests", "package"], { cwd: backend, stdio: "pipe" });
  } catch (error) {
    fail("Backend build failed.", error);
  }
}

const tmp = TMP;
try {
  rmSync(tmp, { recursive: true, force: true });
  mkdirSync(join(tmp, "review"), { recursive: true });
} catch (error) {
  fail(`Could not prepare ${tmp}.`, error);
}

try {
  mkdirSync(PROBE_REVIEW, { recursive: true });
  const catalog = JSON.parse(readFileSync(BASE_CATALOG, "utf8"));
  catalog.fields.push(...probeFieldsFor(catalog));
  writeFileSync(PROBE_CATALOG, JSON.stringify(catalog, null, 2));
} catch (error) {
  fail("Could not write the probe catalog.", error);
}

const replayEnv = { ...process.env };
delete replayEnv.ANTHROPIC_API_KEY;
delete replayEnv.GEMINI_API_KEY;
try {
  execFileSync(
    "java",
    [
      "-jar", jar, "pipeline", "--mode", "replay",
      "--docs", join(REPO, "documents"),
      "--catalog", PROBE_CATALOG,
      "--out", PROBE_OUT,
      "--fixtures", join(REPO, "fixtures"),
    ],
    { cwd: REPO, env: replayEnv, stdio: "pipe" },
  );
} catch (error) {
  fail("Replay with the probe catalog failed.", error);
}
