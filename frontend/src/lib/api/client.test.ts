import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { api, refreshSession, session } from "./client";

const json = (status: number, body?: unknown) =>
  new Response(body === undefined ? null : JSON.stringify(body), { status, headers: { "content-type": "application/json" } });

const authResponse = { accessToken: "new-token", tokenType: "Bearer", expiresInSeconds: 900, staff: { id: "s1" } };

describe("api client", () => {
  const fetchMock = vi.fn<typeof fetch>();

  beforeEach(() => {
    vi.stubGlobal("fetch", fetchMock);
    session.setToken(null);
    session.onExpired(null);
  });
  afterEach(() => {
    fetchMock.mockReset();
    vi.unstubAllGlobals();
  });

  it("shares one refresh call between concurrent callers", async () => {
    fetchMock.mockImplementation(async () => json(200, authResponse));
    const results = await Promise.all([refreshSession(), refreshSession(), refreshSession()]);
    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(results.every((r) => r?.accessToken === "new-token")).toBe(true);
    expect(session.getToken()).toBe("new-token");
  });

  it("treats a 401 from refresh as signed out", async () => {
    fetchMock.mockImplementation(async () => json(401, { code: "UNAUTHORIZED" }));
    session.setToken("stale");
    expect(await refreshSession()).toBeNull();
    expect(session.getToken()).toBeNull();
  });

  it("refreshes once on 401 and retries the original request", async () => {
    session.setToken("old");
    fetchMock
      .mockResolvedValueOnce(json(401, { code: "UNAUTHORIZED" }))
      .mockResolvedValueOnce(json(200, authResponse))
      .mockResolvedValueOnce(json(200, [{ id: "l1" }]));

    expect(await api.get("/api/v1/locations")).toEqual([{ id: "l1" }]);
    expect(fetchMock).toHaveBeenCalledTimes(3);
    const retry = fetchMock.mock.calls[2]?.[1]?.headers as Record<string, string>;
    expect(retry.Authorization).toBe("Bearer new-token");
  });

  it("signals expiry when the refresh fails", async () => {
    const expired = vi.fn();
    session.onExpired(expired);
    session.setToken("old");
    fetchMock.mockResolvedValueOnce(json(401, {})).mockResolvedValueOnce(json(401, {}));
    await expect(api.get("/api/v1/me")).rejects.toMatchObject({ status: 401 });
    expect(expired).toHaveBeenCalledOnce();
  });

  it("surfaces field errors from problem+json", async () => {
    session.setToken("t");
    fetchMock.mockResolvedValueOnce(
      json(400, { detail: "Validation failed", code: "VALIDATION_FAILED", errors: [{ field: "phone", message: "Invalid phone" }] }),
    );
    await expect(api.post("/api/v1/staff", {})).rejects.toMatchObject({
      status: 400,
      code: "VALIDATION_FAILED",
      fieldErrors: [{ field: "phone", message: "Invalid phone" }],
    });
  });
});
