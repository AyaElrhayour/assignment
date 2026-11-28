import { loadCatalog, type FieldDef } from "./oracle.js";
import { probeFieldsFor } from "./probe.mjs";

export const PROBE_FIELDS: FieldDef[] = probeFieldsFor(loadCatalog());
