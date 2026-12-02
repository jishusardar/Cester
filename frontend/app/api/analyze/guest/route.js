import { proxyToBackend } from "@/lib/server-proxy";

export const dynamic = "force-dynamic";

export async function POST(req) {
  return proxyToBackend(req, "/api/testing/public/codetalk");
}
