import { ApiError, createApi } from "./client";

function fakeFetch(status: number, body: unknown, contentType = "application/json") {
  const calls: string[] = [];
  const impl = async (url: string) => {
    calls.push(url);
    const text = typeof body === "string" ? body : JSON.stringify(body);
    return new Response(text, { status, headers: { "Content-Type": contentType } });
  };
  return { impl: impl as typeof fetch, calls };
}

describe("api client", () => {
  it("gets the catalog", async () => {
    const f = fakeFetch(200, { catalog_version: "1", sections: [], fields: [] });
    const catalog = await createApi(f.impl).catalog();
    expect(catalog.catalog_version).toBe("1");
    expect(f.calls).toEqual(["/api/catalog"]);
  });

  it("lists documents", async () => {
    const f = fakeFetch(200, [{ id: "D1", title: "T", caseCount: 1, flags: [] }]);
    const docs = await createApi(f.impl).documents();
    expect(docs[0]?.caseCount).toBe(1);
    expect(f.calls).toEqual(["/api/documents"]);
  });

  it("gets one document, encoding its id", async () => {
    const f = fakeFetch(200, { id: "D 1", title: "T", text: "", extraction: {} });
    await createApi(f.impl).document("D 1");
    expect(f.calls).toEqual(["/api/documents/D%201"]);
  });

  it("throws ApiError with status and server message on 404", async () => {
    const f = fakeFetch(404, { error: "not_found", message: "No document D99" });
    const error = await createApi(f.impl).document("D99").catch((e: unknown) => e);
    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 404, message: "No document D99" });
  });

  it("falls back to the status when the error body is not JSON", async () => {
    const f = fakeFetch(502, "<html>Bad gateway</html>", "text/html");
    await expect(createApi(f.impl).documents()).rejects.toMatchObject({
      status: 502,
      message: "Request failed with status 502",
    });
  });

  it("reports a network failure as ApiError with status 0", async () => {
    const failing = (async () => {
      throw new TypeError("Failed to fetch");
    }) as typeof fetch;
    await expect(createApi(failing).catalog()).rejects.toMatchObject({
      status: 0,
      message: "Cannot reach the API: Failed to fetch",
    });
  });
});
