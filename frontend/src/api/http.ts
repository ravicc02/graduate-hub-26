export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message);
    this.name = "ApiError";
  }
}
export async function api(path: string, body?: unknown) {
  const form = body instanceof FormData;
  const response = await fetch("/api/" + path, {
    method: body ? "POST" : "GET",
    headers: {
      "X-Yanzhou": "1",
      ...(localStorage.accessToken ? { Authorization: `Bearer ${localStorage.accessToken}` } : {}),
      ...(!form && body ? { "Content-Type": "application/json" } : {}),
    },
    body: form ? body : JSON.stringify(body),
    signal: AbortSignal.timeout(45000),
  }).catch(() => {
    throw new ApiError("连接失败，请检查网络后重试", 0);
  });
  if (response.status === 401) {
    localStorage.removeItem("accessToken");
    window.dispatchEvent(new Event("session-expired"));
    throw new ApiError("请登录后继续", 401);
  }
  const text = await response.text();
  let data;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    throw new ApiError("服务暂不可用，请稍后重试", response.status);
  }
  if (!response.ok)
    throw new ApiError(
      data?.message || "请求未成功，请检查数据后重试",
      response.status,
    );
  return data;
}

export async function downloadAttachment(
  id: string,
  recordId: number,
): Promise<Blob> {
  const response = await fetch(
    `/api/files/${encodeURIComponent(id)}/${recordId}`,
    {
      headers: localStorage.accessToken
        ? { Authorization: `Bearer ${localStorage.accessToken}` }
        : {},
      signal: AbortSignal.timeout(45000),
    },
  ).catch(() => {
    throw new ApiError("附件下载连接失败，请重试", 0);
  });
  if (response.status === 401) {
    localStorage.removeItem("accessToken");
    window.dispatchEvent(new Event("session-expired"));
    throw new ApiError("请登录后继续", 401);
  }
  if (!response.ok)
    throw new ApiError("未能读取附件，请刷新后重试", response.status);
  return response.blob();
}
