"use client";

import { Box, RefreshCw, LogIn } from "lucide-react";

export default function Navbar({
  session,
  onCheckSession,
  onLogin,
  onFocusWorkbench,
}) {
  return (
    <nav
      aria-label="Primary"
      className="sticky top-0 z-50 h-16 bg-black/60 backdrop-blur-[8px] border-b border-[#1E1E1E]"
    >
      <div className="max-w-[1200px] mx-auto px-6 h-full flex items-center gap-6">
        <a
          href="#hero"
          className="flex items-center gap-2 font-display font-medium text-[18px] tracking-[-1px] text-white shrink-0"
        >
          <span
            aria-hidden="true"
            className="w-[22px] h-[22px] bg-[#0099FF] rounded-[6px] grid place-items-center text-black"
          >
            <Box className="w-3.5 h-3.5 stroke-[2.2]" />
          </span>
          <span>Cester</span>
        </a>

        <div className="hidden md:flex items-center gap-6 mx-auto text-[14px] text-[#999999]">
          <a
            href="#hero"
            onClick={onFocusWorkbench}
            className="hover:text-white void-transition"
          >
            Try Cester
          </a>
          <a href="#features" className="hover:text-white void-transition">
            Features
          </a>
          <a href="#samples" className="hover:text-white void-transition">
            Samples
          </a>
          <a href="#methods" className="hover:text-white void-transition">
            Methods
          </a>
          <a href="#history" className="hover:text-white void-transition">
            History
          </a>
        </div>

        <div className="flex items-center gap-4 ml-auto md:ml-0">
          <button
            type="button"
            onClick={onCheckSession}
            title="Refresh session status"
            className="inline-flex items-center gap-2 font-mono-code text-[12px] text-[#999999] hover:text-white void-transition cursor-pointer"
          >
            <span
              className={`w-2 h-2 rounded-full ${
                session.authenticated ? "bg-[#00BB88]" : "bg-[#666666]"
              }`}
            />
            <span className="hidden sm:inline">
              {session.checking
                ? "checking..."
                : session.authenticated
                ? session.userName || "signed in"
                : "guest preview"}
            </span>
            <RefreshCw
              className={`w-3 h-3 ${session.checking ? "animate-spin" : ""}`}
            />
          </button>

          <button
            type="button"
            onClick={onLogin}
            className="bg-[#FFFFFF] text-[#0000EE] rounded-[8px] h-[30px] px-[14px] text-[13px] font-medium font-body inline-flex items-center gap-1.5 cursor-pointer void-transition hover:opacity-[0.6386]"
          >
            <LogIn className="w-3.5 h-3.5" />
            <span>{session.authenticated ? "Account" : "Sign in"}</span>
          </button>
        </div>
      </div>
    </nav>
  );
}
