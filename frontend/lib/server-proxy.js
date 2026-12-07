import { NextResponse } from "next/server";

export function getBackendBase() {
  const base = process.env.BACKEND_URL || "http://localhost:8080";
  return base.replace(/\/+$/, "");
}

export function getPublicBackendBase() {
  const base =
    process.env.NEXT_PUBLIC_BACKEND_URL ||
    process.env.BACKEND_URL ||
    "http://localhost:8080";
  return base.replace(/\/+$/, "");
}

function formatUpstreamError(err) {
  const parts = [];
  let current = err;
  while (current && parts.length < 4) {
    if (typeof current.message === "string" && current.message) {
      parts.push(current.message);
    }
    current = current.cause;
  }
  return parts.length > 0
    ? parts.join(": ")
    : "Service is temporarily unavailable.";
}

function createSafeSseStream(upstreamBody, upstreamAbort) {
  const reader = upstreamBody.getReader();
  const encoder = new TextEncoder();

  return new ReadableStream({
    async pull(controller) {
      try {
        const { done, value } = await reader.read();
        if (done) {
          controller.close();
          return;
        }
        controller.enqueue(value);
      } catch (err) {
        if (upstreamAbort.signal.aborted) {
          try {
            controller.close();
          } catch {
            // Stream already closed
          }
          return;
        }
        const detail = formatUpstreamError(err);
        console.warn("[cester proxy] upstream SSE stream terminated:", detail);
        try {
          controller.enqueue(
            encoder.encode(`\n\ndata:[stream interrupted: ${detail}]\n\n`)
          );
          controller.close();
        } catch {
          // Stream already closed
        }
      }
    },
    async cancel() {
      upstreamAbort.abort();
      await reader.cancel().catch(() => {});
    },
  });
}

/**
 * Proxies a frontend request to a fixed internal backend path without
 * exposing upstream URLs or internal route structures to the client.
 */
export async function proxyToBackend(req, upstreamPath) {
  const backendBase = getBackendBase();
  const search = req.nextUrl.search;
  const targetUrl = `${backendBase}${upstreamPath}${search}`;

  const forwardHeaders = new Headers();
  const cookie = req.headers.get("cookie");
  if (cookie) forwardHeaders.set("cookie", cookie);

  const accept = req.headers.get("accept");
  if (accept) forwardHeaders.set("accept", accept);

  const contentType = req.headers.get("content-type");
  if (contentType) forwardHeaders.set("content-type", contentType);

  let body;
  if (req.method !== "GET" && req.method !== "HEAD") {
    body = await req.arrayBuffer();
  }

  const upstreamAbort = new AbortController();
  const onClientAbort = () => upstreamAbort.abort();
  req.signal?.addEventListener("abort", onClientAbort, { once: true });

  try {
    const upstream = await fetch(targetUrl, {
      method: req.method,
      headers: forwardHeaders,
      body,
      redirect: "manual",
      cache: "no-store",
      signal: upstreamAbort.signal,
    });

    if (upstream.status >= 300 && upstream.status < 400) {
      await upstream.body?.cancel().catch(() => {});
      return NextResponse.json(
        {
          error: "AUTH_REQUIRED",
          message: "Please sign in to continue.",
          loginUrl: "/api/auth/login",
        },
        { status: 401 }
      );
    }

    const responseHeaders = new Headers();
    const upstreamType = upstream.headers.get("content-type");
    if (upstreamType) {
      responseHeaders.set("content-type", upstreamType);
    }

    const setCookies = upstream.headers.getSetCookie?.();
    if (setCookies && setCookies.length > 0) {
      for (const value of setCookies) {
        responseHeaders.append("set-cookie", value);
      }
    } else {
      const setCookie = upstream.headers.get("set-cookie");
      if (setCookie) {
        responseHeaders.set("set-cookie", setCookie);
      }
    }

    if (upstreamType?.includes("text/event-stream") && upstream.body) {
      responseHeaders.set("cache-control", "no-cache, no-transform");
      responseHeaders.set("x-accel-buffering", "no");

      const safeStream = createSafeSseStream(upstream.body, upstreamAbort);
      return new NextResponse(safeStream, {
        status: upstream.status,
        headers: responseHeaders,
      });
    }

    const responseBuffer = upstream.body ? await upstream.arrayBuffer() : null;
    return new NextResponse(responseBuffer, {
      status: upstream.status,
      headers: responseHeaders,
    });
  } catch (err) {
    if (req.signal?.aborted) {
      return new NextResponse(null, { status: 499 });
    }
    console.warn("[cester proxy] upstream unreachable:", formatUpstreamError(err));
    return NextResponse.json(
      {
        error: "SERVICE_UNREACHABLE",
        message: "Cester service is temporarily unreachable. Please try again.",
      },
      { status: 502 }
    );
  } finally {
    req.signal?.removeEventListener("abort", onClientAbort);
  }
}
