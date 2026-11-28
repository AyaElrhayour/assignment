import { execFileSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, readdirSync, rmSync, statSync, writeFileSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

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

const tmp = join(e2eDir, ".tmp");
try {
  rmSync(tmp, { recursive: true, force: true });
  mkdirSync(join(tmp, "review"), { recursive: true });
} catch (error) {
  fail(`Could not prepare ${tmp}.`, error);
}

const repo = join(e2eDir, "..");
const baseCatalog = process.env.E2E_CATALOG
  ? resolve(process.env.E2E_CATALOG)
  : join(repo, "catalog", "field_catalog.json");
const probeDir = join(tmp, "probe");
const probeCatalog = join(probeDir, "catalog.json");

try {
  mkdirSync(join(probeDir, "review"), { recursive: true });
  const catalog = JSON.parse(readFileSync(baseCatalog, "utf8"));
  const section = catalog.sections[0].id;
  const probeFields = JSON.parse(readFileSync(join(e2eDir, "support", "probe-fields.json"), "utf8"));
  catalog.fields.push(...probeFields.map((field) => ({ ...field, section })));
  writeFileSync(probeCatalog, JSON.stringify(catalog, null, 2));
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
      "--docs", "documents",
      "--catalog", probeCatalog,
      "--out", join(probeDir, "out"),
      "--fixtures", "fixtures",
    ],
    { cwd: repo, env: replayEnv, stdio: "pipe" },
  );
} catch (error) {
  fail("Replay with the probe catalog failed.", error);
}
