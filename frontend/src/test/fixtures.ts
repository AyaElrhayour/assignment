import type { Api } from "../api/client";
import type { Catalog, DocumentDetail, DocumentSummary } from "../api/types";

export const catalog: Catalog = {
  catalog_version: "t-1",
  sections: [
    { id: "s_who", label: "Who" },
    { id: "s_what", label: "What" },
  ],
  fields: [
    { id: "f_name", label: "Name", section: "s_who", type: "string" },
    { id: "f_years", label: "Years", section: "s_who", type: "integer" },
    {
      id: "f_kind",
      label: "Kind",
      section: "s_who",
      type: "coded",
      options: [
        { code: "k_a", label: "Kind A" },
        { code: "k_b", label: "Kind B" },
      ],
    },
    { id: "f_amount", label: "Amount", section: "s_what", type: "number" },
    { id: "f_when", label: "When", section: "s_what", type: "date" },
    {
      id: "f_tags",
      label: "Tags",
      section: "s_what",
      type: "coded_multi",
      options: [
        { code: "t_x", label: "Tag X" },
        { code: "t_y", label: "Tag Y" },
      ],
    },
    { id: "f_items", label: "Items", section: "s_what", type: "string_list" },
  ],
};

export const text = "😀 Report. Ann, aged 54, took 2.5 mg on 4 May 2025.\nShe had a rash.\n";

export const detail: DocumentDetail = {
  id: "T1",
  title: "Report title",
  text,
  review: {},
  extraction: {
    document_id: "T1",
    catalog_version: "t-1",
    model: "anthropic/m",
    flags: ["multiple_patients"],
    cases: [
      {
        case_index: 0,
        label: "Ann, 54",
        fields: {
          f_name: { status: "extracted", value: "Ann", confidence: "high", provenance: [{ quote: "Ann", start: 10, end: 13 }] },
          f_years: {
            status: "extracted",
            value: 54,
            confidence: "medium",
            provenance: [{ quote: "aged 54", start: 15, end: 22 }],
          },
          f_kind: { status: "extracted", value: "k_b", confidence: "low", provenance: [{ quote: "Ann", start: 10, end: 13 }] },
          f_amount: { status: "conflict", note: "2.5 or 25" },
          f_when: {
            status: "extracted",
            value: "2025-05-04",
            confidence: "high",
            provenance: [{ quote: "4 May 2025", start: 39, end: 49 }],
          },
          f_tags: {
            status: "extracted",
            value: ["t_y"],
            confidence: "high",
            provenance: [{ quote: "rash", start: 61, end: 65 }],
          },
          f_items: { status: "unknown", note: "not stated" },
        },
      },
      {
        case_index: 1,
        label: "Second patient",
        fields: {
          f_name: { status: "extracted", value: "Bo", confidence: "high", provenance: [{ quote: "She", start: 51, end: 54 }] },
        },
      },
    ],
  },
};

export const summaries: DocumentSummary[] = [
  { id: "T1", title: "Report title", caseCount: 2, flags: ["multiple_patients"], progress: { reviewed: 0, total: 14 } },
  { id: "T2", title: "Second report", caseCount: 0, flags: ["no_adverse_event"], progress: { reviewed: 0, total: 0 } },
];

export function fakeApi(overrides: Partial<Api> = {}): Api {
  return {
    catalog: async () => catalog,
    documents: async () => summaries,
    document: async (id) => {
      if (id === "T1") {
        return detail;
      }
      return {
        id,
        title: "Second report",
        text: "Nothing happened.\n",
        review: {},
        extraction: { document_id: id, catalog_version: "t-1", model: "anthropic/m", flags: ["no_adverse_event"], cases: [] },
      };
    },
    duplicates: async () => ({ groups: [] }),
    review: async (_id, _caseIndex, _fieldId, request) => {
      const { action, value } = request;
      return action === "clear" ? null : { action, ...(value === undefined ? {} : { value }), at: "2026-11-28T09:00:00Z" };
    },
    ...overrides,
  };
}
