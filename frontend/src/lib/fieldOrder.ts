import type { CaseOutput, Catalog, FieldDef } from "../api/types";
import { fieldRisk, type Risk } from "./risk";

export interface FieldGroup {
  id: string;
  label: string;
  fields: FieldDef[];
}

/** Catalog sections in catalog order; a field naming an undeclared section gets a group of its own at the end. */
export function fieldGroups(catalog: Catalog, visible: (f: FieldDef) => boolean): FieldGroup[] {
  const groups = catalog.sections.map((s) => ({ id: s.id, label: s.label, fields: [] as FieldDef[] }));
  const byId = new Map(groups.map((group) => [group.id, group]));
  for (const f of catalog.fields.filter(visible)) {
    let group = byId.get(f.section);
    if (!group) {
      group = { id: f.section, label: f.section, fields: [] };
      byId.set(f.section, group);
      groups.push(group);
    }
    group.fields.push(f);
  }
  return groups.filter((group) => group.fields.length > 0);
}

export function riskFilter(caseOutput: CaseOutput, filter: Risk | null): (f: FieldDef) => boolean {
  return (f) => filter === null || fieldRisk(caseOutput.fields[f.id]) === filter;
}

/** The field ids in the order the panel shows them, so the keyboard moves the way the eye reads. */
export function visibleFieldIds(catalog: Catalog, caseOutput: CaseOutput, filter: Risk | null): string[] {
  return fieldGroups(catalog, riskFilter(caseOutput, filter)).flatMap((g) => g.fields.map((f) => f.id));
}
