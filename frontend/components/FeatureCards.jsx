"use client";

import { ArrowRight } from "lucide-react";

const FEATURE_CARDS = [
  {
    tag: "DEBUGGING",
    title: "Spot hidden bugs & edge cases",
    description:
      "Paste any function or service method and Cester traces null-safety gaps, off-by-one branches, and unexpected runtime failures line by line.",
    image: "/images/feature-debug.svg",
    alt: "Illustration of Cester highlighting a faulty code branch and resolving it cleanly",
    sampleCode: `public BigDecimal calculateDiscount(User user, BigDecimal cartTotal) {
    if (cartTotal.compareTo(BigDecimal.ZERO) <= 0) {
        return BigDecimal.ZERO;
    }
    if (user.getTier().equals("PRO")) {
        return cartTotal.multiply(new BigDecimal("0.20"));
    }
    return cartTotal.multiply(new BigDecimal("0.05"));
}`,
    samplePrompt:
      "Find null-safety bugs, edge cases, and suggest a safer implementation.",
    mode: "codetalk",
  },
  {
    tag: "TEST GENERATION",
    title: "Automated unit & boundary tests",
    description:
      "Turn raw implementation logic into structured unit test suites covering happy paths, invalid inputs, and boundary conditions.",
    image: "/images/feature-tests.svg",
    alt: "Illustration of a function branching into four verified unit test tiles",
    sampleCode: `export function clampScore(value, min = 0, max = 100) {
  if (Number.isNaN(value)) return min;
  return Math.min(max, Math.max(min, value));
}`,
    samplePrompt:
      "Generate comprehensive unit tests covering NaN, negative bounds, and edge values.",
    mode: "codetalk",
  },
  {
    tag: "DIALOGUE",
    title: "Conversational follow-up reasoning",
    description:
      "Ask follow-up questions, challenge assumptions, or switch into quick Q&A mode to clarify algorithms and architecture in real time.",
    image: "/images/feature-dialogue.svg",
    alt: "Illustration of conversational code dialogue streaming in real time",
    sampleCode: "",
    samplePrompt:
      "What is the cleanest way to prevent race conditions when retrying idempotent webhooks?",
    mode: "talk",
  },
  {
    tag: "SECURITY AUDIT",
    title: "Catch injection & concurrency risks",
    description:
      "Scan queries, async loops, and input handlers for SQL injection, race conditions, and unsafe state mutations before code reaches production.",
    image: "/images/feature-security.svg",
    alt: "Illustration of code passing through a security inspection aperture",
    sampleCode: `def fetch_user_orders(conn, user_email):
    cursor = conn.cursor()
    query = f"SELECT id, total FROM orders WHERE email = '{user_email}'"
    cursor.execute(query)
    return cursor.fetchall()`,
    samplePrompt:
      "Audit this query for security vulnerabilities and show a parameterized fix.",
    mode: "codetalk",
  },
  {
    tag: "POLYGLOT",
    title: "Multi-language code comprehension",
    description:
      "Reason fluently across Java, JavaScript, TypeScript, Python, and SQL with structured explanations and drop-in refactored code blocks.",
    image: "/images/feature-multilang.svg",
    alt: "Illustration of multi-language syntax modules connected to a central reasoning core",
    sampleCode: `async function processBatch(items, handler) {
  const results = [];
  items.forEach(async (item) => {
    const res = await handler(item);
    results.push(res);
  });
  return results;
}`,
    samplePrompt:
      "Explain why this async loop drops results and rewrite it with Promise.all.",
    mode: "codetalk",
  },
  {
    tag: "SESSION MEMORY",
    title: "Saved snapshots & instant reload",
    description:
      "Sign in with Google to preserve your debugging history, monitor available credits, and reload any previous code snippet straight back into the editor.",
    image: "/images/feature-history.jpg",
    alt: "Illustration of stacked dark-glass code snapshot cards linked along a timeline",
    sampleCode: "",
    samplePrompt: "",
    mode: "history",
  },
];

export default function FeatureCards({ onTryFeature }) {
  return (
    <section id="features" className="py-[96px] border-t border-[#1E1E1E]">
      <div className="max-w-[1200px] mx-auto px-6">
        <div className="max-w-[680px]">
          <p className="font-mono-code text-[12px] tracking-[1px] uppercase text-[#0099FF]">
            Features
          </p>
          <h2 className="font-display font-medium text-[34px] sm:text-[44px] leading-[1.1] tracking-[-1.8px] mt-3 mb-3">
            Built to debug, reason, and verify.
          </h2>
          <p className="text-[#999999] text-[15px] leading-[1.6]">
            The dialogue format makes it possible for Cester to answer follow-up
            questions, pinpoint subtle defects, suggest fixes, and generate
            reliable test coverage directly alongside your code.
          </p>
        </div>

        <div className="mt-10 grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
          {FEATURE_CARDS.map((card) => (
            <article
              key={card.tag}
              className="group rounded-[15px] border border-[#1E1E1E] hover:border-[#0099FF]/70 bg-[#0a0a0a] overflow-hidden flex flex-col void-transition"
            >
              <div className="relative aspect-[16/9] w-full overflow-hidden bg-[#050608] border-b border-[#1E1E1E]">
                <img
                  src={card.image}
                  alt={card.alt}
                  loading="lazy"
                  className="w-full h-full object-cover group-hover:scale-[1.03] transition-transform duration-500"
                />
                <div
                  aria-hidden="true"
                  className="pointer-events-none absolute inset-x-0 bottom-0 h-12 bg-gradient-to-t from-[#0a0a0a] to-transparent"
                />
              </div>

              <div className="p-5 flex-1 flex flex-col justify-between">
                <div>
                  <span className="inline-block font-mono-code text-[10.5px] tracking-[0.8px] uppercase px-2 py-0.5 rounded-[6px] bg-[#111111] border border-[#1E1E1E] text-[#0099FF]">
                    {card.tag}
                  </span>
                  <h3 className="font-display font-medium text-[19px] leading-[1.25] tracking-[-0.4px] text-white mt-3">
                    {card.title}
                  </h3>
                  <p className="text-[13.5px] text-[#999999] mt-2 leading-[1.55]">
                    {card.description}
                  </p>
                </div>

                <div className="mt-5 pt-3.5 border-t border-[#1E1E1E] flex items-center justify-between">
                  <button
                    type="button"
                    onClick={() => onTryFeature(card)}
                    className="font-mono-code text-[12px] text-white hover:text-[#0099FF] inline-flex items-center gap-1.5 cursor-pointer void-transition"
                  >
                    <span>
                      {card.mode === "history"
                        ? "View saved sessions"
                        : "Try in workbench"}
                    </span>
                    <ArrowRight className="w-3.5 h-3.5 group-hover:translate-x-0.5 transition-transform" />
                  </button>
                </div>
              </div>
            </article>
          ))}
        </div>
      </div>
    </section>
  );
}
