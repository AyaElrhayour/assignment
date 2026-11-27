import type { Catalog, DocumentDetail, DocumentSummary } from "./types";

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
}

export function createApi(fetchImpl: typeof fetch = (...args) => fetch(...args)): Api {
  async function get<T>(path: string): Promise<T> {
    let response: Response;
    try {
      response = await fetchImpl(path);
    } catch (e) {
      throw new ApiError(0, `Cannot reach the API: ${e instanceof Error ? e.message : String(e)}`);
    }
    if (!response.ok) {
      throw new ApiError(response.status, await errorMessage(response));
    }
    return (await response.json()) as T;
  }

  return {
    catalog: () => get<Catalog>("/api/catalog"),
    documents: () => get<DocumentSummary[]>("/api/documents"),
    document: (id) => get<DocumentDetail>(`/api/documents/${encodeURIComponent(id)}`),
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
