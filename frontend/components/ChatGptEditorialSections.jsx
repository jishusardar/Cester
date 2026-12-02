"use client";

import { useState } from "react";
import { ArrowUpLeft, CheckCircle2, AlertTriangle, Sparkles } from "lucide-react";

const SAMPLES = [
  {
    id: "null-safety",
    label: "Debugging a null-safety flaw",
    mode: "codetalk",
    prompt:
      "Find edge cases, null bugs, and write unit tests for this discount method.",
    code: `public BigDecimal calculateDiscount(User user, BigDecimal cartTotal) {
    if (cartTotal.compareTo(BigDecimal.ZERO) <= 0) {
        return BigDecimal.ZERO;
    }
    if (user.getTier().equals("PRO")) {
        return cartTotal.multiply(new BigDecimal("0.20"));
    }
    return cartTotal.multiply(new BigDecimal("0.05"));
}`,
    response: `Potential NullPointerExceptions & edge cases:
1. cartTotal may be null before compareTo() is invoked.
2. user or user.getTier() may be null — calling "PRO".equals(user.getTier()) avoids NPE.
3. Monetary rounding: specify RoundingMode.HALF_UP (scale 2) on multiplied totals.

Suggested guard:
if (cartTotal == null || cartTotal.compareTo(BigDecimal.ZERO) <= 0) {
    return BigDecimal.ZERO;
}`,
  },
  {
    id: "async-race",
    label: "Fixing an async batch race",
    mode: "codetalk",
    prompt:
      "Why does this batch worker return an empty array? Show the fix and tests.",
    code: `async function processBatch(items, handler) {
  const results = [];
  items.forEach(async (item) => {
    const res = await handler(item);
    results.push(res);
  });
  return results;
}`,
    response: `Root cause:
Array.prototype.forEach does not await async callbacks. processBatch returns [] immediately before any handler(item) promise resolves.

Recommended fix:
export async function processBatch(items, handler) {
  if (!Array.isArray(items) || items.length === 0) return [];
  return Promise.all(items.map((item) => handler(item)));
}`,
  },
  {
    id: "sql-audit",
    label: "Auditing SQL injection",
    mode: "codetalk",
    prompt:
      "Audit this database helper for security issues and provide a parameterized version.",
    code: `def fetch_user_orders(conn, user_email):
    cursor = conn.cursor()
    query = f"SELECT id, total FROM orders WHERE email = '{user_email}'"
    cursor.execute(query)
    return cursor.fetchall()`,
    response: `Critical vulnerability: SQL Injection
Interpolating user_email directly into the SQL string lets an attacker manipulate the WHERE clause.

Parameterized fix:
def fetch_user_orders(conn, user_email):
    with conn.cursor() as cursor:
        cursor.execute(
            "SELECT id, total FROM orders WHERE email = %s",
            (user_email,),
        )
        return cursor.fetchall()`,
  },
  {
    id: "followup-qa",
    label: "Challenging a premise in Q&A",
    mode: "talk",
    prompt:
      "Should I mock the entire database layer in every unit test so my suite hits 100% coverage?",
    code: "",
    response: `Over-mocking every database call often verifies mock expectations rather than real query behavior.

A balanced testing strategy:
• Keep unit tests pure for domain calculations and edge cases (no mocks needed).
• Use realistic integration tests against an ephemeral database for SQL queries, constraints, and migrations.
• Aim for meaningful behavioral confidence rather than chasing 100% line coverage blindly.`,
  },
];

const METHODS = [
  {
    step: "01",
    title: "Context-aware code parsing",
    body: "Cester inspects your pasted snippet alongside your question, identifying control flow, dependencies, type boundaries, and potential failure paths.",
  },
  {
    step: "02",
    title: "Dialogue-first refinement",
    body: "Responses stream token by token in a conversational terminal so you can ask follow-ups, request alternative refactors, or drill into specific test cases.",
  },
  {
    step: "03",
    title: "Instant preview & saved workspace",
    body: "Start testing immediately in guest preview, or sign in with Google to persist conversations, track credit usage, and reload code snapshots anytime.",
  },
];

const CAPABILITIES = [
  "Traces null-pointer risks, boundary bugs, and concurrency issues",
  "Generates structured unit and edge-case tests in seconds",
  "Answers follow-up questions and explains trade-offs clearly",
  "Supports Java, JavaScript, TypeScript, Python, SQL, and more",
];

const LIMITATIONS = [
  "Cester analyzes static snippets without executing or compiling your full repository.",
  "It may occasionally produce plausible-looking fixes or tests that require adjustment for custom internal types.",
  "Results are sensitive to missing surrounding context—including relevant signatures improves accuracy.",
  "Always run and review generated tests locally before merging into production.",
];

export default function ChatGptEditorialSections({ onLoadSample }) {
  const [activeId, setActiveId] = useState(SAMPLES[0].id);
  const activeSample = SAMPLES.find((s) => s.id === activeId) || SAMPLES[0];

  return (
    <>
      {/* SAMPLES SECTION (inspired by openai.com/index/chatgpt/ Samples) */}
      <section id="samples" className="py-[96px] border-t border-[#1E1E1E]">
        <div className="max-w-[1200px] mx-auto px-6">
          <div className="flex flex-col md:flex-row md:items-end justify-between gap-6">
            <div className="max-w-[680px]">
              <p className="font-mono-code text-[12px] tracking-[1px] uppercase text-[#0099FF]">
                Samples
              </p>
              <h2 className="font-display font-medium text-[34px] sm:text-[44px] leading-[1.1] tracking-[-1.8px] mt-3 mb-3">
                See how Cester reasons through code.
              </h2>
              <p className="text-[#999999] text-[15px] leading-[1.6]">
                Explore real debugging and testing dialogues below, or load any
                example directly into the live workbench above.
              </p>
            </div>

            <button
              type="button"
              onClick={() => onLoadSample(activeSample)}
              className="bg-[#DEDEDE] text-[#000000] rounded-[10px] h-[34px] px-4 text-[13.5px] font-medium inline-flex items-center gap-1.5 cursor-pointer hover:opacity-[0.6386] void-transition shrink-0 self-start md:self-auto"
            >
              <ArrowUpLeft className="w-3.5 h-3.5" />
              <span>Load sample into Workbench</span>
            </button>
          </div>

          {/* Sample Selector Tabs */}
          <div className="mt-8 flex flex-wrap gap-2">
            {SAMPLES.map((sample) => {
              const isActive = sample.id === activeId;
              return (
                <button
                  key={sample.id}
                  type="button"
                  onClick={() => setActiveId(sample.id)}
                  className={`h-[34px] px-3.5 rounded-[8px] font-mono-code text-[12px] border cursor-pointer void-transition ${
                    isActive
                      ? "bg-[#111111] border-[#0099FF] text-white"
                      : "bg-[#0a0a0a] border-[#1E1E1E] text-[#999999] hover:text-white hover:border-[#767676]"
                  }`}
                >
                  {sample.label}
                </button>
              );
            })}
          </div>

          {/* Sample Dialogue Card */}
          <div className="mt-5 rounded-[15px] border border-[#1E1E1E] bg-[#0a0a0a] overflow-hidden grid grid-cols-1 lg:grid-cols-2">
            <div className="p-6 border-b lg:border-b-0 lg:border-r border-[#1E1E1E] flex flex-col justify-between bg-[#0a0a0a]">
              <div>
                <div className="flex items-center justify-between gap-2 font-mono-code text-[11px] text-[#0099FF]">
                  <span>USER PROMPT</span>
                  <span className="text-[#666666]">
                    {activeSample.mode === "talk"
                      ? "Quick Q&A"
                      : "Code Analysis"}
                  </span>
                </div>
                <p className="mt-3 text-[15px] text-white font-medium leading-[1.55]">
                  “{activeSample.prompt}”
                </p>

                {activeSample.code ? (
                  <pre className="mt-4 p-4 rounded-[10px] bg-[#111111] border border-[#1E1E1E] font-mono-code text-[12px] leading-[1.6] text-[#d4d4d4] overflow-x-auto void-scrollbar">
                    <code>{activeSample.code}</code>
                  </pre>
                ) : (
                  <div className="mt-4 p-4 rounded-[10px] bg-[#111111] border border-[#1E1E1E] font-mono-code text-[12px] text-[#666666]">
                    // Conversational prompt — no code snippet required
                  </div>
                )}
              </div>
            </div>

            <div className="p-6 bg-[#111111] crt-scanlines flex flex-col justify-between">
              <div>
                <div className="flex items-center gap-2 font-mono-code text-[11px] text-[#00BB88]">
                  <Sparkles className="w-3.5 h-3.5" />
                  <span>CESTER RESPONSE</span>
                </div>
                <pre className="mt-3 font-mono-code text-[12.5px] leading-[1.7] text-[#e2e8f0] whitespace-pre-wrap break-words">
                  {activeSample.response}
                </pre>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* METHODS & LIMITATIONS SECTION (inspired by openai.com/index/chatgpt/) */}
      <section id="methods" className="py-[96px] border-t border-[#1E1E1E]">
        <div className="max-w-[1200px] mx-auto px-6">
          <div className="max-w-[680px]">
            <p className="font-mono-code text-[12px] tracking-[1px] uppercase text-[#0099FF]">
              Methods &amp; Limitations
            </p>
            <h2 className="font-display font-medium text-[34px] sm:text-[44px] leading-[1.1] tracking-[-1.8px] mt-3 mb-3">
              Designed for transparent dialogue.
            </h2>
            <p className="text-[#999999] text-[15px] leading-[1.6]">
              Cester pairs conversational reasoning with a dedicated code
              viewport so engineers can inspect assumptions, iterate quickly,
              and stay in control of every change.
            </p>
          </div>

          {/* 3-Column Flush Methods Bento */}
          <div className="mt-10 grid grid-cols-1 md:grid-cols-3 gap-0 border border-[#1E1E1E] rounded-[15px] overflow-hidden">
            {METHODS.map((item) => (
              <div
                key={item.step}
                className="border border-[#1E1E1E] bg-[#0a0a0a] p-6 flex flex-col justify-between"
              >
                <div>
                  <span className="font-mono-code text-[12px] text-[#0099FF]">
                    {item.step}
                  </span>
                  <h3 className="font-display font-medium text-[20px] tracking-[-0.5px] text-white mt-2">
                    {item.title}
                  </h3>
                  <p className="text-[13.5px] text-[#999999] mt-2 leading-[1.6]">
                    {item.body}
                  </p>
                </div>
              </div>
            ))}
          </div>

          {/* Capabilities vs Limitations Split */}
          <div className="mt-6 grid grid-cols-1 md:grid-cols-2 gap-5">
            <div className="rounded-[15px] border border-[#1E1E1E] bg-[#0a0a0a] p-6">
              <div className="flex items-center gap-2 font-mono-code text-[12px] uppercase tracking-[0.8px] text-[#00BB88]">
                <CheckCircle2 className="w-4 h-4" />
                <span>Capabilities</span>
              </div>
              <ul className="mt-4 space-y-3">
                {CAPABILITIES.map((cap) => (
                  <li
                    key={cap}
                    className="flex items-start gap-2.5 text-[14px] text-[#d4d4d4] leading-[1.55]"
                  >
                    <span className="w-1.5 h-1.5 rounded-full bg-[#00BB88] mt-2 shrink-0" />
                    <span>{cap}</span>
                  </li>
                ))}
              </ul>
            </div>

            <div className="rounded-[15px] border border-[#1E1E1E] bg-[#0a0a0a] p-6">
              <div className="flex items-center gap-2 font-mono-code text-[12px] uppercase tracking-[0.8px] text-[#0099FF]">
                <AlertTriangle className="w-4 h-4" />
                <span>Known Limitations</span>
              </div>
              <ul className="mt-4 space-y-3">
                {LIMITATIONS.map((lim) => (
                  <li
                    key={lim}
                    className="flex items-start gap-2.5 text-[14px] text-[#999999] leading-[1.55]"
                  >
                    <span className="w-1.5 h-1.5 rounded-full bg-[#0099FF] mt-2 shrink-0" />
                    <span>{lim}</span>
                  </li>
                ))}
              </ul>
            </div>
          </div>
        </div>
      </section>
    </>
  );
}
