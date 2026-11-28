import { execFileSync } from "node:child_process";
import { existsSync, mkdirSync, readdirSync, rmSync, statSync } from "node:fs";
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
