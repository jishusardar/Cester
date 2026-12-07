import { NextResponse } from "next/server";
import { getPublicBackendBase } from "@/lib/server-proxy";

export const dynamic = "force-dynamic";

export async function GET() {
  const loginUrl = `${getPublicBackendBase()}/oauth2/authorization/google`;
  return NextResponse.redirect(loginUrl);
}
