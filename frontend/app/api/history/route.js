import { proxyToBackend } from "@/lib/server-proxy";

export const dynamic = "force-dynamic";

export async function GET(req) {
  return proxyToBackend(req, "/api/testing/audit/chat-history");
}
