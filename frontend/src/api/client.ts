import type {
  Catalog,
  DocumentDetail,
  DocumentSummary,
  Duplicates,
  ReviewEntry,
  ReviewRequest,
} from "./types";

export class ApiError extends Error {
  readonly status: number;

  constructor(status: number, message: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
  }
}

export interface Api {
  catalog(): Promise<Catalog>;
  documents(): Promise<DocumentSummary[]>;
  document(id: string): Promise<DocumentDetail>;
  review(docId: string, caseIndex: number, fieldId: string, request: ReviewRequest): Promise<ReviewEntry | null>;
  duplicates(): Promise<Duplicates>;
}

export function createApi(fetchImpl: typeof fetch = (...args) => fetch(...args)): Api {
  async function call<T>(path: string, init?: RequestInit): Promise<T> {
    let response: Response;
    try {
      response = await (init ? fetchImpl(path, init) : fetchImpl(path));
    } catch (e) {
      throw new ApiError(0, `Cannot reach the API: ${e instanceof Error ? e.message : String(e)}`);
    }
    if (!response.ok) {
      throw new ApiError(response.status, await errorMessage(response));
    }
    if (response.status === 204) {
      return null as T;
    }
    return (await response.json()) as T;
  }

  return {
    catalog: () => call<Catalog>("/api/catalog"),
    documents: () => call<DocumentSummary[]>("/api/documents"),
    duplicates: () => call<Duplicates>("/api/duplicates"),
    document: (id) => call<DocumentDetail>(`/api/documents/${encodeURIComponent(id)}`),
    review: (docId, caseIndex, fieldId, request) =>
      call<ReviewEntry | null>(
        `/api/documents/${encodeURIComponent(docId)}/cases/${caseIndex}/fields/${encodeURIComponent(fieldId)}`,
        { method: "PATCH", headers: { "Content-Type": "application/json" }, body: JSON.stringify(request) },
      ),
  };
}

async function errorMessage(response: Response): Promise<string> {
  const body: unknown = await response.json().catch(() => null);
  if (body && typeof body === "object" && "message" in body && typeof body.message === "string") {
    return body.message;
  }
  return `Request failed with status ${response.status}`;
}

export const api = createApi();
