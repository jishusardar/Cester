"use client";

import { useMemo, useRef, useEffect, useState } from "react";
import {
  Play,
  Square,
  ClipboardPaste,
  Trash2,
  Code2,
  Copy,
  Check,
  LogIn,
  Terminal,
} from "lucide-react";

const SAMPLE_SNIPPETS = [
  {
    label: "Java · Spring Service",
    prompt: "Find edge cases, null bugs, and write unit tests for this method.",
    code: `public BigDecimal calculateDiscount(User user, BigDecimal cartTotal) {
    if (cartTotal.compareTo(BigDecimal.ZERO) <= 0) {
        return BigDecimal.ZERO;
    }
    if (user.getTier().equals("PRO")) {
        return cartTotal.multiply(new BigDecimal("0.20"));
    }
    return cartTotal.multiply(new BigDecimal("0.05"));
}`,
  },
  {
    label: "JS · Async Queue",
    prompt: "Review concurrency bugs and race conditions in this queue worker.",
    code: `async function processBatch(items, handler) {
  const results = [];
  items.forEach(async (item) => {
    const res = await handler(item);
    results.push(res);
  });
  return results;
}`,
  },
  {
    label: "Python · SQL Query",
    prompt: "Audit for security vulnerabilities and suggest parameterized fixes.",
    code: `def fetch_user_orders(conn, user_email):
    cursor = conn.cursor()
    query = f"SELECT id, total FROM orders WHERE email = '{user_email}'"
    cursor.execute(query)
    return cursor.fetchall()`,
  },
];

function renderFormattedAgentText(text) {
  if (!text) return null;
  const parts = text.split(/(```[\s\S]*?```)/g);
  return parts.map((part, idx) => {
    if (part.startsWith("```") && part.endsWith("```")) {
      const inner = part.slice(3, -3);
      const firstNewline = inner.indexOf("\n");
      const lang =
        firstNewline !== -1 ? inner.slice(0, firstNewline).trim() : "";
      const codeBody =
        firstNewline !== -1 ? inner.slice(firstNewline + 1) : inner;
      return (
        <pre
          key={idx}
          className="my-2 p-3 rounded-[8px] bg-[#111111] border border-[#1E1E1E] text-[#FFFFFF] overflow-x-auto text-[11.5px] leading-[1.55] void-scrollbar"
        >
          {lang ? (
            <div className="text-[10px] uppercase tracking-[1px] text-[#0099FF] mb-1.5">
              {lang}
            </div>
          ) : null}
          <code>{codeBody}</code>
        </pre>
      );
    }
    return (
      <span key={idx} className="whitespace-pre-wrap break-words">
        {part}
      </span>
    );
  });
}

export default function SplitWorkbench({
  code,
  onCodeChange,
  prompt,
  onPromptChange,
  mode,
  onModeChange,
  messages,
  streaming,
  authenticated,
  guestLimitExceeded,
  onSubmit,
  onStop,
  onClearChat,
  onLogin,
  editorRef,
}) {
  const [copiedId, setCopiedId] = useState(null);
  const [sampleIndex, setSampleIndex] = useState(0);
  const chatEndRef = useRef(null);
  const gutterRef = useRef(null);
  const internalEditorRef = useRef(null);
  const resolvedEditorRef = editorRef || internalEditorRef;

  const lineCount = useMemo(() => {
    if (!code) return 1;
    return code.split("\n").length;
  }, [code]);

  useEffect(() => {
    chatEndRef.current?.scrollIntoView({ behavior: "smooth", block: "end" });
  }, [messages, streaming]);

  useEffect(() => {
    if (gutterRef.current && resolvedEditorRef.current) {
      gutterRef.current.scrollTop = resolvedEditorRef.current.scrollTop;
    }
  }, [code, resolvedEditorRef]);

  const handleLoadSample = () => {
    const sample = SAMPLE_SNIPPETS[sampleIndex % SAMPLE_SNIPPETS.length];
    onCodeChange(sample.code);
    onPromptChange(sample.prompt);
    setSampleIndex((prev) => prev + 1);
  };

  const handlePasteFromClipboard = async () => {
    try {
      const text = await navigator.clipboard.readText();
      if (text) {
        onCodeChange(text);
      }
    } catch {
      resolvedEditorRef.current?.focus();
    }
  };

  const handleCopyMessage = async (id, text) => {
    try {
      await navigator.clipboard.writeText(text);
      setCopiedId(id);
      setTimeout(() => setCopiedId(null), 1500);
    } catch {
      // Clipboard blocked
    }
  };

  const handleEditorScroll = (e) => {
    if (gutterRef.current) {
      gutterRef.current.scrollTop = e.currentTarget.scrollTop;
    }
  };

  const handlePromptKeyDown = (e) => {
    if (e.key === "Enter" && !e.shiftKey) {
      e.preventDefault();
      if (!streaming) onSubmit();
    }
  };

  return (
    <div className="mt-10 border border-[#0099FF] rounded-[15px] bg-[#111111] overflow-hidden grid grid-cols-1 lg:grid-cols-[1fr_430px] lg:h-[540px] shadow-[0_0_0_1px_rgba(0,153,255,0.12)]">
      {/* LEFT PANEL: Code Paste Viewport */}
      <div className="hc-view-wash p-4 sm:p-5 flex flex-col min-w-0 min-h-0 lg:h-full">
        <div className="flex flex-wrap items-center justify-between gap-3 mb-3.5 shrink-0">
          <div className="flex items-center gap-2">
            <span className="w-[10px] h-[10px] rounded-full bg-[#1E1E1E] border border-[#767676]" />
            <span className="w-[10px] h-[10px] rounded-full bg-[#1E1E1E] border border-[#767676]" />
            <span className="w-[10px] h-[10px] rounded-full bg-[#1E1E1E] border border-[#767676]" />
            <span className="ml-2 font-mono-code text-[11px] text-[#999999] hidden sm:inline">
              code-viewport · paste target
            </span>
          </div>

          <div className="flex items-center gap-2 flex-wrap">
            <button
              type="button"
              onClick={handleLoadSample}
              className="h-[26px] px-2.5 rounded-[6px] bg-[#1E1E1E] border border-[#767676]/50 text-[11px] font-mono-code text-[#FFFFFF] hover:opacity-[0.6386] void-transition inline-flex items-center gap-1.5 cursor-pointer"
            >
              <Code2 className="w-3 h-3 text-[#0099FF]" />
              <span>Sample</span>
            </button>
            <button
              type="button"
              onClick={handlePasteFromClipboard}
              className="h-[26px] px-2.5 rounded-[6px] bg-[#1E1E1E] border border-[#767676]/50 text-[11px] font-mono-code text-[#FFFFFF] hover:opacity-[0.6386] void-transition inline-flex items-center gap-1.5 cursor-pointer"
            >
              <ClipboardPaste className="w-3 h-3 text-[#0099FF]" />
              <span>Paste</span>
            </button>
            <button
              type="button"
              onClick={() => onCodeChange("")}
              disabled={!code}
              className="h-[26px] px-2.5 rounded-[6px] bg-[#000000] border border-[#767676]/50 text-[11px] font-mono-code text-[#999999] hover:text-white disabled:opacity-30 void-transition inline-flex items-center gap-1 cursor-pointer disabled:cursor-not-allowed"
            >
              <Trash2 className="w-3 h-3" />
              <span>Clear</span>
            </button>
          </div>
        </div>

        {/* Inner Code Frame */}
        <div className="h-[380px] lg:h-auto lg:flex-1 lg:min-h-0 border border-[#767676] rounded-[8px] bg-[#0a0a0a] flex flex-col overflow-hidden">
          <div className="flex-1 flex min-h-0 overflow-hidden relative">
            <div
              ref={gutterRef}
              aria-hidden="true"
              onWheel={(e) => {
                if (resolvedEditorRef.current) {
                  resolvedEditorRef.current.scrollTop += e.deltaY;
                }
              }}
              className="w-11 pt-4 pb-6 pr-2.5 text-right select-none font-mono-code text-[12px] leading-[21px] text-[#666666] bg-[#0a0a0a] border-r border-[#1E1E1E] overflow-hidden shrink-0"
            >
              {Array.from({ length: Math.max(lineCount, 18) }, (_, i) => (
                <div key={i}>{i + 1}</div>
              ))}
            </div>

            <textarea
              ref={resolvedEditorRef}
              value={code}
              onChange={(e) => onCodeChange(e.target.value)}
              onScroll={handleEditorScroll}
              wrap={code ? "off" : "soft"}
              spellCheck={false}
              aria-label="Paste your source code here"
              placeholder={
                authenticated
                  ? "// Paste your code here (Ctrl+V) to analyze with Cester\n// Cester will inspect bugs, edge cases, complexity, and suggest unit tests."
                  : "// Paste your code here (Ctrl+V) to try Cester in guest preview\n// Ask for bug fixes, edge-case checks, or tests — sign in anytime to save sessions."
              }
              className="flex-1 w-full h-full p-4 bg-transparent text-[#FFFFFF] placeholder:text-[#666666] font-mono-code text-[12.5px] leading-[21px] resize-none overflow-auto focus:outline-none void-scrollbar"
            />
          </div>

          <div className="h-9 shrink-0 px-3.5 border-t border-[#1E1E1E] bg-[#0a0a0a] flex items-center justify-between gap-3 font-mono-code text-[11px] text-[#999999]">
            <div className="flex items-center gap-3">
              <span>
                {lineCount} {lineCount === 1 ? "line" : "lines"}
              </span>
              <span className="text-[#666666]">·</span>
              <span>{code.length} chars</span>
            </div>
            <div className="flex items-center gap-2">
              <span className="text-[#666666]">mode:</span>
              <span className="text-[#0099FF]">
                {mode === "codetalk"
                  ? authenticated
                    ? "Code Analysis"
                    : "Guest Preview"
                  : "Quick Q&A"}
              </span>
            </div>
          </div>
        </div>
      </div>

      {/* RIGHT PANEL: AI Response Terminal */}
      <div className="border-t lg:border-t-0 lg:border-l border-[#767676] bg-[#0a0a0a] crt-scanlines flex flex-col min-w-0 min-h-0 h-[540px] lg:h-full">
        <div className="px-4 py-2.5 border-b border-[#1E1E1E] flex items-center justify-between gap-2 font-mono-code text-[11px] shrink-0">
          <div className="flex items-center gap-2 text-[#999999]">
            <Terminal className="w-3.5 h-3.5 text-[#0099FF]" />
            <span className="text-white">cester › dialogue</span>
            {streaming ? (
              <span className="px-2 py-0.5 rounded-full bg-[#00BB88] text-black font-bold text-[10px]">
                STREAMING
              </span>
            ) : null}
          </div>
          <div className="flex items-center gap-1.5">
            <button
              type="button"
              onClick={() =>
                onModeChange(mode === "codetalk" ? "talk" : "codetalk")
              }
              title="Switch between full Code Analysis and Quick Q&A"
              className="px-2 py-0.5 rounded-[6px] border border-[#767676]/60 text-[10px] text-[#999999] hover:text-white cursor-pointer void-transition"
            >
              {mode === "codetalk"
                ? authenticated
                  ? "Code Analysis"
                  : guestLimitExceeded
                  ? "Preview limit"
                  : "Guest Preview"
                : "Quick Q&A"}
            </button>
            <button
              type="button"
              onClick={onClearChat}
              className="px-2 py-0.5 rounded-[6px] text-[10px] text-[#666666] hover:text-white cursor-pointer void-transition"
            >
              clear
            </button>
          </div>
        </div>

        {/* Terminal Stream Output */}
        <div className="flex-1 overflow-y-auto p-4 font-mono-code text-[12px] leading-[1.7] space-y-3.5 void-scrollbar">
          {messages.map((msg) => (
            <div key={msg.id} className="group">
              <div className="flex items-center justify-between gap-2">
                <span
                  className={
                    msg.role === "error"
                      ? "text-[#ff6b6b]"
                      : msg.role === "system"
                      ? "text-[#00BB88]"
                      : "text-[#0099FF]"
                  }
                >
                  {msg.role} ›
                </span>
                <div className="flex items-center gap-2 opacity-0 group-hover:opacity-100 void-transition">
                  {msg.modeLabel ? (
                    <span className="text-[10px] text-[#666666]">
                      {msg.modeLabel}
                    </span>
                  ) : null}
                  {msg.text ? (
                    <button
                      type="button"
                      onClick={() => handleCopyMessage(msg.id, msg.text)}
                      className="text-[#666666] hover:text-white cursor-pointer"
                      title="Copy message"
                    >
                      {copiedId === msg.id ? (
                        <Check className="w-3 h-3 text-[#00BB88]" />
                      ) : (
                        <Copy className="w-3 h-3" />
                      )}
                    </button>
                  ) : null}
                </div>
              </div>

              <div
                className={
                  msg.role === "you"
                    ? "text-[#FFFFFF] mt-0.5"
                    : msg.role === "error"
                    ? "text-[#ff9b9b] mt-0.5"
                    : "text-[#999999] mt-0.5"
                }
              >
                {msg.role === "agent" ? (
                  <div className="text-[#d4d4d4]">
                    {renderFormattedAgentText(msg.text)}
                    {msg.streaming ? (
                      <span className="cursor-blink ml-1" aria-hidden="true" />
                    ) : null}
                  </div>
                ) : (
                  <span className="whitespace-pre-wrap break-words">
                    {msg.text}
                  </span>
                )}
              </div>

              {msg.authPrompt ? (
                <div className="mt-2">
                  <button
                    type="button"
                    onClick={onLogin}
                    className="h-[28px] px-3 rounded-[8px] bg-[#FFFFFF] text-[#0000EE] text-[12px] font-body font-medium inline-flex items-center gap-1.5 cursor-pointer hover:opacity-[0.6386] void-transition"
                  >
                    <LogIn className="w-3.5 h-3.5" />
                    <span>Sign in with Google</span>
                  </button>
                </div>
              ) : null}
            </div>
          ))}

          {!streaming ? (
            <div className="text-[#999999]">
              <span className="text-[#0099FF]">you ›</span>{" "}
              <span className="text-[#666666]">awaiting input</span>
              <span className="cursor-blink ml-1" aria-hidden="true" />
            </div>
          ) : null}
          <div ref={chatEndRef} />
        </div>

        {/* Prompt Input Dock */}
        <div className="p-3 border-t border-[#1E1E1E] bg-[#0a0a0a] shrink-0">
          <div className="flex items-start gap-2 rounded-[8px] border border-[#767676]/70 focus-within:border-[#0099FF] bg-[#111111] px-3 py-2 void-transition">
            <span className="font-mono-code text-[12px] text-[#0099FF] pt-0.5 shrink-0">
              you ›
            </span>
            <textarea
              rows={2}
              value={prompt}
              onChange={(e) => onPromptChange(e.target.value)}
              onKeyDown={handlePromptKeyDown}
              placeholder={
                mode === "codetalk"
                  ? "Describe a bug, ask for unit tests, or request a review... (Enter to send)"
                  : "Ask a coding question directly... (Enter to send)"
              }
              className="flex-1 bg-transparent text-[#FFFFFF] placeholder:text-[#666666] font-mono-code text-[12px] leading-[1.5] resize-none focus:outline-none void-scrollbar"
            />
          </div>

          <div className="mt-2.5 flex items-center justify-between gap-2">
            <span className="font-mono-code text-[10px] text-[#666666]">
              {mode === "codetalk"
                ? !authenticated && guestLimitExceeded
                  ? "Guest preview complete · Sign in required"
                  : !authenticated
                  ? "Guest preview · sends pasted code + prompt"
                  : "Sends pasted code + prompt"
                : "Conversational Q&A · prompt only"}
            </span>

            {streaming ? (
              <button
                type="button"
                onClick={onStop}
                className="h-[30px] px-3 rounded-[8px] bg-[#1E1E1E] border border-[#767676] text-[#FFFFFF] text-[12px] font-medium inline-flex items-center gap-1.5 cursor-pointer hover:opacity-[0.6355] void-transition"
              >
                <Square className="w-3 h-3 fill-current" />
                <span>Stop</span>
              </button>
            ) : !authenticated && guestLimitExceeded && mode === "codetalk" ? (
              <button
                type="button"
                onClick={onLogin}
                className="h-[30px] px-3.5 rounded-[8px] bg-[#FFFFFF] text-[#0000EE] text-[12px] font-medium inline-flex items-center gap-1.5 cursor-pointer hover:opacity-[0.6386] void-transition"
              >
                <LogIn className="w-3.5 h-3.5" />
                <span>Sign in to continue</span>
              </button>
            ) : (
              <button
                type="button"
                onClick={onSubmit}
                className="h-[30px] px-3.5 rounded-[8px] bg-[#DEDEDE] text-[#000000] text-[12px] font-medium inline-flex items-center gap-1.5 cursor-pointer hover:opacity-[0.6386] void-transition"
              >
                <Play className="w-3 h-3 fill-current" />
                <span>
                  {mode === "codetalk" ? "Analyze Code" : "Ask Cester"}
                </span>
              </button>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
