"use client";

import { RefreshCw } from "lucide-react";

function formatNumber(val, fallback = "—") {
  if (val === null || val === undefined || val === "") return fallback;
  return String(val);
}

function formatDate(iso) {
  if (!iso) return "—";
  try {
    return new Date(iso).toLocaleString();
  } catch {
    return String(iso);
  }
}

export default function TelemetryBento({
  summary,
  session,
  lastLatencyMs,
  onRefreshSummary,
  loadingSummary,
}) {
  const tokenLeftNum =
    summary?.tokenLeft !== undefined && summary?.tokenLeft !== null
      ? Number(summary.tokenLeft)
      : null;
  const hasEnoughCredits = tokenLeftNum === null || tokenLeftNum > 0.5;

  return (
    <section id="workspace" className="py-[96px] border-t border-[#1E1E1E]">
      <div className="max-w-[1200px] mx-auto px-6">
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div>
            <p className="font-mono-code text-[12px] tracking-[1px] uppercase text-[#0099FF]">
              Workspace &amp; Usage
            </p>
            <h2 className="font-display font-medium text-[34px] sm:text-[44px] leading-[1.1] tracking-[-1.8px] mt-3 mb-2">
              Your session, clearly metered.
            </h2>
            <p className="text-[#999999] text-[15px] max-w-[640px]">
              Monitor your available balance, completed analyses, and recent
              session activity in one unified workspace overview.
            </p>
          </div>

          <button
            type="button"
            onClick={onRefreshSummary}
            disabled={loadingSummary}
            className="bg-[#FFFFFF] text-[#000000] rounded-[8px] h-[30px] px-3 text-[13px] font-medium inline-flex items-center gap-1.5 cursor-pointer hover:opacity-[0.6386] void-transition disabled:opacity-30"
          >
            <RefreshCw
              className={`w-3.5 h-3.5 ${loadingSummary ? "animate-spin" : ""}`}
            />
            <span>Refresh Usage</span>
          </button>
        </div>

        {/* Flush 0px-gap Bento Grid */}
        <div className="mt-10 grid grid-cols-1 md:grid-cols-3 gap-0 border border-[#1E1E1E] rounded-[15px] overflow-hidden">
          <div className="border border-[#1E1E1E] flex flex-col">
            <div className="px-4 py-3.5 font-mono-code text-[12px] text-[#999999]">
              Available Credits
            </div>
            <div className="flex-1 min-h-[110px] media-fade-bottom p-4 flex items-end justify-between">
              <span className="font-display font-medium text-[40px] tracking-[-2px] leading-none">
                {formatNumber(summary?.tokenLeft, "—")}
              </span>
              <span
                className={`rounded-full font-mono-code text-[11px] font-bold px-2.5 py-0.5 ${
                  hasEnoughCredits
                    ? "bg-[#00BB88] text-black"
                    : "bg-[#ff6b6b] text-black"
                }`}
              >
                {hasEnoughCredits ? "ACTIVE" : "LOW BALANCE"}
              </span>
            </div>
          </div>

          <div className="border border-[#1E1E1E] flex flex-col md:row-span-2">
            <div className="px-4 py-3.5 font-mono-code text-[12px] text-[#999999]">
              Workspace Capabilities
            </div>
            <div className="flex-1 min-h-[220px] media-fade-bottom p-4 flex flex-col justify-between">
              <div className="w-full">
                <div className="flex justify-between font-mono-code text-[11px] text-[#666666] pb-1.5 border-b border-[#1E1E1E]">
                  <span>capability</span>
                  <span>availability</span>
                </div>
                <div className="flex justify-between font-mono-code text-[11px] text-[#FFFFFF] py-2 border-b border-[#1E1E1E]">
                  <span>Code Analysis</span>
                  <span className="text-[#0099FF]">real-time stream</span>
                </div>
                <div className="flex justify-between font-mono-code text-[11px] text-[#999999] py-2 border-b border-[#1E1E1E]">
                  <span>Quick Q&amp;A</span>
                  <span>conversational</span>
                </div>
                <div className="flex justify-between font-mono-code text-[11px] text-[#999999] py-2 border-b border-[#1E1E1E]">
                  <span>Session Snapshots</span>
                  <span>auto-saved</span>
                </div>
                <div className="flex justify-between font-mono-code text-[11px] text-[#999999] py-2">
                  <span>Account Access</span>
                  <span>Google Sign-In</span>
                </div>
              </div>
            </div>
          </div>

          <div className="border border-[#1E1E1E] flex flex-col">
            <div className="px-4 py-3.5 font-mono-code text-[12px] text-[#999999]">
              Completed Runs
            </div>
            <div className="flex-1 min-h-[110px] media-fade-bottom p-4 flex items-end">
              <span className="font-display font-medium text-[40px] tracking-[-2px] leading-none">
                {formatNumber(summary?.totalActivities, "0")}
              </span>
            </div>
          </div>

          <div className="border border-[#1E1E1E] flex flex-col">
            <div className="px-4 py-3.5 font-mono-code text-[12px] text-[#999999]">
              Credits Used
            </div>
            <div className="flex-1 min-h-[110px] media-fade-bottom p-4 flex items-end">
              <span className="font-mono-code font-bold text-[22px] text-white">
                {formatNumber(summary?.totalTokensUsed, "0.0")}
              </span>
            </div>
          </div>

          <div className="border border-[#1E1E1E] flex flex-col">
            <div className="px-4 py-3.5 font-mono-code text-[12px] text-[#999999]">
              Last Session
            </div>
            <div className="flex-1 min-h-[110px] media-fade-bottom p-4 flex items-end">
              <span className="font-mono-code text-[12.5px] text-[#999999]">
                {formatDate(summary?.lastActivityAt)}
              </span>
            </div>
          </div>
        </div>

        {/* Glass Accent Tiles Band */}
        <div className="mt-6 rounded-[15px] p-6 bg-gradient-to-br from-[#0a0a0a] to-[#1a1a1a] border border-[#1E1E1E]">
          <div className="grid grid-cols-1 md:grid-cols-3 gap-5">
            <div className="glass-tile grid grid-cols-2">
              <div className="p-4 border border-white/10">
                <div className="font-mono-code text-[11px] text-[#cfeaff]">
                  account
                </div>
                <div className="font-display font-medium text-[20px] mt-1">
                  {session.authenticated ? "Signed in" : "Guest"}
                </div>
              </div>
              <div className="p-4 border border-white/10">
                <div className="font-mono-code text-[11px] text-[#cfeaff]">
                  mode
                </div>
                <div className="font-display font-medium text-[20px] mt-1">
                  Dialogue
                </div>
              </div>
            </div>

            <div className="glass-tile grid grid-cols-2">
              <div className="p-4 border border-white/10">
                <div className="font-mono-code text-[11px] text-[#cfeaff]">
                  delivery
                </div>
                <div className="font-display font-medium text-[20px] mt-1">
                  Live Stream
                </div>
              </div>
              <div className="p-4 border border-white/10">
                <div className="font-mono-code text-[11px] text-[#cfeaff]">
                  response
                </div>
                <div className="font-display font-medium text-[20px] mt-1">
                  {lastLatencyMs ? `${lastLatencyMs}ms` : "—"}
                </div>
              </div>
            </div>

            <div className="glass-plain border border-white/10 p-4 flex flex-col justify-center">
              <div className="font-mono-code text-[11px] text-[#cfeaff]">
                status
              </div>
              <div className="font-display font-medium text-[20px] mt-1">
                {session.authenticated
                  ? "history synced"
                  : "sign in to save"}
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
