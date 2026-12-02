export class ApiError extends Error {
  constructor(message, status, code, loginUrl, details) {
    super(message);
    this.status = status;
    this.code = code;
    this.loginUrl = loginUrl;
    this.details = details;
  }
}

export function getOAuthLoginUrl() {
  return "/api/auth/login";
}

async function parseErrorResponse(res, options = {}) {
  const text = await res.text().catch(() => "");
  let parsed = null;
  try {
    parsed = text ? JSON.parse(text) : null;
  } catch {
    parsed = null;
  }

  const errorTag = typeof parsed?.error === "string" ? parsed.error : "";
  const isLimitReached = errorTag.toLowerCase() === "limit reached";
  const isSignInLimitMessage =
    typeof parsed?.message === "string" &&
    parsed.message.toLowerCase().includes("sign in");

  if (
    (options.isPublic &&
      (res.status === 401 || res.status === 429 || isLimitReached)) ||
    (isLimitReached && isSignInLimitMessage)
  ) {
    throw new ApiError(
      String(
        parsed?.message?.trim() ||
          "Guest preview limit reached. Sign in with Google to continue."
      ),
      res.status || 401,
      "PUBLIC_LIMIT_EXCEEDED",
      getOAuthLoginUrl(),
      parsed
    );
  }

  if (isLimitReached) {
    throw new ApiError(
      String(
        parsed?.message?.trim() || "Rate limit reached. Try again shortly."
      ),
      res.status || 429,
      "RATE_LIMIT_EXCEEDED",
      undefined,
      parsed
    );
  }

  if (res.status === 401 || parsed?.error === "AUTH_REQUIRED") {
    throw new ApiError(
      String(parsed?.message || "Sign in with Google to continue."),
      401,
      "AUTH_REQUIRED",
      getOAuthLoginUrl(),
      parsed
    );
  }

  if (res.status === 402) {
    throw new ApiError(
      String(parsed?.message || "Insufficient credits to run this request."),
      402,
      "INSUFFICIENT_CREDITS",
      undefined,
      parsed
    );
  }

  throw new ApiError(
    String(parsed?.message || text || `Request failed (${res.status})`),
    res.status,
    String(parsed?.error || `HTTP_${res.status}`),
    undefined,
    parsed ?? text
  );
}

/**
 * Parses a Server-Sent Events (text/event-stream) ReadableStream without
 * stripping token spacing.
 */
async function consumeSseStream(res, onChunk) {
  if (!res.body) {
    const fallback = await res.text();
    onChunk(fallback, fallback);
    return fallback;
  }

  const reader = res.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";
  let accumulated = "";
  let currentEventLines = [];

  const flushEvent = () => {
    if (currentEventLines.length === 0) return;
    const payload = currentEventLines.join("\n");
    currentEventLines = [];
    if (payload.length === 0) return;
    accumulated += payload;
    onChunk(accumulated, payload);
  };

  while (true) {
    const { done, value } = await reader.read();
    if (done) break;

    buffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, "\n");
    const lines = buffer.split("\n");
    buffer = lines.pop() ?? "";

    for (const line of lines) {
      if (line === "") {
        flushEvent();
      } else if (line.startsWith("data:")) {
        currentEventLines.push(line.slice(5));
      } else if (
        line.startsWith("event:") ||
        line.startsWith("id:") ||
        line.startsWith("retry:") ||
        line.startsWith(":")
      ) {
        // SSE metadata or comment line
      } else {
        accumulated += line;
        onChunk(accumulated, line);
      }
    }
  }

  if (buffer.length > 0) {
    if (buffer.startsWith("data:")) {
      currentEventLines.push(buffer.slice(5));
    } else {
      accumulated += buffer;
      onChunk(accumulated, buffer);
    }
  }
  flushEvent();

  return accumulated;
}

export async function callHomeEndpoint() {
  const start = performance.now();
  const res = await fetch("/api/session", {
    method: "GET",
    credentials: "include",
    cache: "no-store",
  });
  if (!res.ok) await parseErrorResponse(res);
  const data = await res.text();
  return {
    status: res.status,
    data,
    durationMs: Math.round(performance.now() - start),
  };
}

async function streamPostAnalysis(path, payload, onChunk, options = {}) {
  const start = performance.now();
  const res = await fetch(path, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "text/event-stream",
    },
    credentials: "include",
    body: JSON.stringify(payload),
    signal: options.signal,
  });

  if (!res.ok) {
    await parseErrorResponse(res, {
      isPublic: Boolean(options.isPublic),
    });
  }
  const text = await consumeSseStream(res, onChunk);
  return {
    status: res.status,
    text,
    durationMs: Math.round(performance.now() - start),
  };
}

export async function streamCodeTalk(payload, onChunk, options = {}) {
  return streamPostAnalysis("/api/analyze", payload, onChunk, {
    ...options,
    isPublic: false,
  });
}

export async function streamPublicCodeTalk(payload, onChunk, options = {}) {
  return streamPostAnalysis("/api/analyze/guest", payload, onChunk, {
    ...options,
    isPublic: true,
  });
}

export async function streamTalk(input, onChunk, options = {}) {
  const start = performance.now();
  const params = new URLSearchParams({ input });
  const res = await fetch(`/api/chat?${params.toString()}`, {
    method: "GET",
    headers: {
      Accept: "text/event-stream",
    },
    credentials: "include",
    signal: options.signal,
  });

  if (!res.ok) await parseErrorResponse(res);
  const text = await consumeSseStream(res, onChunk);
  return {
    status: res.status,
    text,
    durationMs: Math.round(performance.now() - start),
  };
}

export async function fetchAuditSummary() {
  const start = performance.now();
  const res = await fetch("/api/usage", {
    method: "GET",
    credentials: "include",
    cache: "no-store",
  });
  if (!res.ok) await parseErrorResponse(res);
  const data = await res.json();
  return {
    status: res.status,
    data,
    durationMs: Math.round(performance.now() - start),
  };
}

export async function fetchAuditActivities() {
  const start = performance.now();
  const res = await fetch("/api/activities", {
    method: "GET",
    credentials: "include",
    cache: "no-store",
  });
  if (!res.ok) await parseErrorResponse(res);
  const data = await res.json();
  return {
    status: res.status,
    data,
    durationMs: Math.round(performance.now() - start),
  };
}

export async function fetchChatHistory() {
  const start = performance.now();
  const res = await fetch("/api/history", {
    method: "GET",
    credentials: "include",
    cache: "no-store",
  });
  if (!res.ok) await parseErrorResponse(res);
  const data = await res.json();
  return {
    status: res.status,
    data,
    durationMs: Math.round(performance.now() - start),
  };
}
