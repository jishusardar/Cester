"use client";

import { useState } from "react";
import { RefreshCw, ArrowUpLeft, Clock } from "lucide-react";

function formatTime(iso) {
  if (!iso) return "—";
  try {
    return new Date(iso).toLocaleString();
  } catch {
    return String(iso);
  }
}

export default function HistoryInspector({
  chatHistory,
  activities,
  loading,
  onRefresh,
  onLoadIntoCanvas,
}) {
  const [tab, setTab] = useState("chat");

  const items = tab === "chat" ? chatHistory : activities;

  return (
    <section id="history" className="py-[96px] border-t border-[#1E1E1E]">
      <div className="max-w-[1200px] mx-auto px-6">
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div>
            <p className="font-mono-code text-[12px] tracking-[1px] uppercase text-[#0099FF]">
              Saved Sessions
            </p>
            <h2 className="font-display font-medium text-[34px] sm:text-[44px] leading-[1.1] tracking-[-1.8px] mt-3 mb-2">
              Previous runs &amp; code snapshots.
            </h2>
            <p className="text-[#999999] text-[15px] max-w-[640px]">
              Revisit your past conversations and activity snapshots, or load
              any saved snippet straight back into the workbench.
            </p>
          </div>

          <div className="flex items-center gap-2">
            <div className="inline-flex rounded-[8px] border border-[#1E1E1E] bg-[#111111] p-0.5">
              <button
                type="button"
                onClick={() => setTab("chat")}
                className={`px-3 h-[28px] rounded-[6px] font-mono-code text-[11.5px] cursor-pointer void-transition ${
                  tab === "chat"
                    ? "bg-[#1E1E1E] text-white"
                    : "text-[#999999] hover:text-white"
                }`}
              >
                Conversations ({chatHistory.length})
              </button>
              <button
                type="button"
                onClick={() => setTab("activities")}
                className={`px-3 h-[28px] rounded-[6px] font-mono-code text-[11.5px] cursor-pointer void-transition ${
                  tab === "activities"
                    ? "bg-[#1E1E1E] text-white"
                    : "text-[#999999] hover:text-white"
                }`}
              >
                Activity Log ({activities.length})
              </button>
            </div>

            <button
              type="button"
              onClick={onRefresh}
              disabled={loading}
              className="bg-[#FFFFFF] text-[#000000] rounded-[8px] h-[30px] px-3 text-[13px] font-medium inline-flex items-center gap-1.5 cursor-pointer hover:opacity-[0.6386] void-transition disabled:opacity-30"
            >
              <RefreshCw
                className={`w-3.5 h-3.5 ${loading ? "animate-spin" : ""}`}
              />
              <span>Load</span>
            </button>
          </div>
        </div>

        <div className="mt-8 border border-[#1E1E1E] rounded-[15px] bg-[#111111] overflow-hidden">
          {items.length === 0 ? (
            <div className="p-12 text-center">
              <div className="font-mono-code text-[12px] text-[#999999]">
                No {tab === "chat" ? "saved conversations" : "activity records"}{" "}
                loaded yet.
              </div>
              <p className="text-[13px] text-[#666666] mt-1">
                Sign in with Google and click Load to view your saved sessions.
              </p>
            </div>
          ) : (
            <div className="divide-y divide-[#1E1E1E]">
              {items.map((item, idx) => (
                <div
                  key={item.activityId || item.id || idx}
                  className="p-5 bg-[#0a0a0a] hover:bg-[#111111] void-transition flex flex-col gap-3"
                >
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <div className="flex items-center gap-2.5 font-mono-code text-[11.5px]">
                      <span className="px-2 py-0.5 rounded-[6px] bg-[#1E1E1E] text-[#0099FF]">
                        {item.activityType || "CODE_ANALYSIS"}
                      </span>
                      <span className="text-[#666666]">
                        {item.activityId
                          ? item.activityId.slice(0, 8)
                          : `#${idx + 1}`}
                      </span>
                      {item.tokenUsedNow !== null &&
                      item.tokenUsedNow !== undefined ? (
                        <span className="text-[#999999]">
                          -{item.tokenUsedNow} cr
                        </span>
                      ) : null}
                    </div>

                    <div className="flex items-center gap-3">
                      <span className="font-mono-code text-[11px] text-[#666666] inline-flex items-center gap-1">
                        <Clock className="w-3 h-3" />
                        {formatTime(item.createdAt)}
                      </span>
                      <button
                        type="button"
                        onClick={() => onLoadIntoCanvas(item)}
                        className="h-[28px] px-2.5 rounded-[8px] bg-[#FFFFFF] text-[#000000] text-[12px] font-medium inline-flex items-center gap-1 cursor-pointer hover:opacity-[0.6386] void-transition"
                      >
                        <ArrowUpLeft className="w-3.5 h-3.5" />
                        <span>Load into Workbench</span>
                      </button>
                    </div>
                  </div>

                  {item.userPrompt ? (
                    <div className="font-mono-code text-[12px] text-white">
                      <span className="text-[#0099FF]">you › </span>
                      {item.userPrompt}
                    </div>
                  ) : null}

                  <div className="grid grid-cols-1 lg:grid-cols-2 gap-3">
                    {item.codeSnippet ? (
                      <pre className="p-3 rounded-[8px] bg-[#111111] border border-[#1E1E1E] font-mono-code text-[11px] text-[#999999] max-h-[140px] overflow-auto void-scrollbar">
                        {item.codeSnippet}
                      </pre>
                    ) : null}
                    {item.aiResponse ? (
                      <pre
                        className={`p-3 rounded-[8px] bg-[#111111] border border-[#1E1E1E] font-mono-code text-[11px] text-[#d4d4d4] max-h-[140px] overflow-auto whitespace-pre-wrap break-words void-scrollbar ${
                          !item.codeSnippet ? "lg:col-span-2" : ""
                        }`}
                      >
                        {item.aiResponse}
                      </pre>
                    ) : null}
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </section>
  );
}
