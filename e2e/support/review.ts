import type { APIRequestContext } from "@playwright/test";
import { existsSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { loadCatalog, loadOutput } from "./oracle.js";
import { PORTS, REVIEW_DIR } from "./paths.js";

export async function clearAll(request: APIRequestContext, docId: string): Promise<void> {
  const catalog = loadCatalog();
  for (const output of loadOutput(docId).cases) {
    for (const field of catalog.fields) {
      const response = await request.patch(
        `http://localhost:${PORTS.api}/api/documents/${docId}/cases/${output.case_index}/fields/${field.id}`,
        { data: { action: "clear" } },
      );
      if (!response.ok()) throw new Error(`clear ${docId}/${output.case_index}/${field.id}: ${response.status()}`);
    }
  }
}

export function reviewFile(docId: string): unknown {
  const path = join(REVIEW_DIR, `${docId}.json`);
  return existsSync(path) ? JSON.parse(readFileSync(path, "utf8")) : {};
}
