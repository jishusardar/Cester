"use client";

import { Lock, LogIn, RefreshCw } from "lucide-react";

export default function ForceLoginModal({
  open,
  message,
  checkingSession,
  onLogin,
  onCheckSession,
}) {
  if (!open) return null;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="force-login-title"
      className="fixed inset-0 z-50 bg-black/85 backdrop-blur-md flex items-center justify-center p-4"
    >
      <div className="max-w-[460px] w-full rounded-[15px] border border-[#0099FF] bg-[#0a0a0a] p-6 shadow-[0_0_50px_rgba(0,153,255,0.2)]">
        <div className="flex items-center justify-between gap-3">
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-[#ff6b6b]/15 border border-[#ff6b6b]/40 font-mono-code text-[11px] text-[#ff9b9b]">
            <Lock className="w-3 h-3" />
            <span>GUEST PREVIEW COMPLETE</span>
          </span>
          <span className="font-mono-code text-[11px] text-[#666666]">
            Cester Account
          </span>
        </div>

        <h2
          id="force-login-title"
          className="font-display font-medium text-[26px] leading-[1.15] tracking-[-1px] text-white mt-4"
        >
          Sign in to continue with Cester.
        </h2>

        <p className="text-[14px] text-[#999999] mt-2.5 leading-[1.55]">
          {message ||
            "You have reached the guest preview limit. Sign in with Google to continue analyzing code."}
        </p>

        <div className="mt-4 rounded-[8px] border border-[#1E1E1E] bg-[#111111] p-3 font-mono-code text-[11.5px] text-[#999999]">
          Signing in unlocks full{" "}
          <span className="text-[#0099FF]">Code Analysis</span>,{" "}
          <span className="text-white">Quick Q&amp;A</span>, and saved session
          snapshots without losing your pasted code.
        </div>

        <div className="mt-6 flex flex-col sm:flex-row items-stretch sm:items-center gap-2.5">
          <button
            type="button"
            onClick={onLogin}
            className="flex-1 h-[38px] px-4 rounded-[8px] bg-[#FFFFFF] text-[#0000EE] text-[13.5px] font-medium font-body inline-flex items-center justify-center gap-2 cursor-pointer hover:opacity-[0.6386] void-transition"
          >
            <LogIn className="w-4 h-4" />
            <span>Sign in with Google</span>
          </button>

          <button
            type="button"
            onClick={onCheckSession}
            disabled={checkingSession}
            className="h-[38px] px-3.5 rounded-[8px] bg-[#111111] border border-[#767676]/60 text-[#FFFFFF] text-[12.5px] font-mono-code inline-flex items-center justify-center gap-1.5 cursor-pointer hover:border-[#0099FF] void-transition disabled:opacity-40"
          >
            <RefreshCw
              className={`w-3.5 h-3.5 ${checkingSession ? "animate-spin" : ""}`}
            />
            <span>{checkingSession ? "Checking..." : "Recheck"}</span>
          </button>
        </div>
      </div>
    </div>
  );
}
