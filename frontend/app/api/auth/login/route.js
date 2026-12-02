import { NextResponse } from "next/server";
import { getBackendBase } from "@/lib/server-proxy";

export const dynamic = "force-dynamic";

export async function GET() {
  const loginUrl = `${getBackendBase()}/oauth2/authorization/google`;
  return NextResponse.redirect(loginUrl);
}
