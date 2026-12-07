"use client";

import { useState, useRef, useEffect, useCallback } from "react";
import Navbar from "@/components/Navbar";
import SplitWorkbench from "@/components/SplitWorkbench";
import FeatureCards from "@/components/FeatureCards";
import ChatGptEditorialSections from "@/components/ChatGptEditorialSections";
import TelemetryBento from "@/components/TelemetryBento";
import HistoryInspector from "@/components/HistoryInspector";
import Footer from "@/components/Footer";
import ForceLoginModal from "@/components/ForceLoginModal";
import {
  ApiError,
  callHomeEndpoint,
  fetchAuditActivities,
  fetchAuditSummary,
  fetchChatHistory,
  getOAuthLoginUrl,
  streamCodeTalk,
  streamPublicCodeTalk,
  streamTalk,
} from "@/lib/api";

const INITIAL_MESSAGES = [
  {
    id: "boot-1",
    role: "agent",
    text: "Cester ready — paste code in the viewport or ask a question below.",
  },
  {
    id: "boot-2",
    role: "plan",
    text: "1. Paste a function or snippet\n2. Ask Cester to debug, review, or write unit tests\n3. Refine the fix through follow-up dialogue",
  },
];

function createId(prefix) {
  return `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
}

export default function HomePage() {
  const [code, setCode] = useState("");
  const [prompt, setPrompt] = useState("");
  const [mode, setMode] = useState("codetalk");
  const [messages, setMessages] = useState(INITIAL_MESSAGES);
  const [streaming, setStreaming] = useState(false);

  const [session, setSession] = useState({
    authenticated: false,
    welcomeText: null,
    userName: null,
    checking: false,
    error: null,
  });

  const [summary, setSummary] = useState(null);
  const [loadingSummary, setLoadingSummary] = useState(false);
  const [activities, setActivities] = useState([]);
  const [chatHistory, setChatHistory] = useState([]);
  const [loadingHistory, setLoadingHistory] = useState(false);

  const [lastLatencyMs, setLastLatencyMs] = useState(null);
  const [guestLimitExceeded, setGuestLimitExceeded] = useState(false);
  const [limitErrorMessage, setLimitErrorMessage] = useState(null);

  const editorRef = useRef(null);
  const abortRef = useRef(null);
  const lastSessionCheckRef = useRef(0);

  const handleLogin = useCallback(() => {
    const loginUrl = getOAuthLoginUrl();
    const popup = window.open(
      loginUrl,
      "cester_oauth2",
      "width=540,height=680,noopener=false"
    );
    if (!popup) {
      window.location.href = loginUrl;
    }
  }, []);

  const loadSummary = useCallback(async () => {
    setLoadingSummary(true);
    try {
      const res = await fetchAuditSummary();
      setSummary(res.data);
      setLastLatencyMs(res.durationMs);
      return res.data;
    } catch {
      return null;
    } finally {
      setLoadingSummary(false);
    }
  }, []);

  const loadHistory = useCallback(async () => {
    setLoadingHistory(true);
    try {
      const [histRes, actRes] = await Promise.all([
        fetchChatHistory(),
        fetchAuditActivities(),
      ]);
      const histList = Array.isArray(histRes.data) ? histRes.data : [];
      const actList = Array.isArray(actRes.data) ? actRes.data : [];
      setChatHistory(histList);
      setActivities(actList);
      setLastLatencyMs(histRes.durationMs);
    } catch {
      // Unauthenticated or service unavailable
    } finally {
      setLoadingHistory(false);
    }
  }, []);

  const checkSession = useCallback(async () => {
    lastSessionCheckRef.current = Date.now();
    setSession((prev) => ({ ...prev, checking: true, error: null }));
    try {
      const res = await callHomeEndpoint();
      const match = res.data.match(/^Welcome Home\s+(.+)$/i);
      const userName = match ? match[1].trim() : res.data;
      setSession({
        authenticated: true,
        welcomeText: res.data,
        userName,
        checking: false,
        error: null,
      });
      setGuestLimitExceeded(false);
      setLimitErrorMessage(null);
      setLastLatencyMs(res.durationMs);
      loadSummary();
    } catch (err) {
      setSession({
        authenticated: false,
        welcomeText: null,
        userName: null,
        checking: false,
        error: err?.message || "Not authenticated",
      });
    }
  }, [loadSummary]);

  useEffect(() => {
    checkSession();
    const onFocus = () => {
      if (Date.now() - lastSessionCheckRef.current > 15000) {
        checkSession();
      }
    };
    const onMessage = (event) => {
      if (event?.data?.type === "cester-auth-success") {
        checkSession();
      }
    };
    window.addEventListener("focus", onFocus);
    window.addEventListener("message", onMessage);
    return () => {
      window.removeEventListener("focus", onFocus);
      window.removeEventListener("message", onMessage);
    };
  }, [checkSession]);

  const handleStopStream = () => {
    abortRef.current?.abort();
    abortRef.current = null;
    setStreaming(false);
    setMessages((prev) =>
      prev.map((m) => (m.streaming ? { ...m, streaming: false } : m))
    );
  };

  const handleSubmitWorkbench = async (overrideMode) => {
    const activeMode = overrideMode || mode;
    const trimmedPrompt = prompt.trim();
    const trimmedCode = code.trim();

    if (activeMode === "codetalk" && !trimmedCode && !trimmedPrompt) {
      setMessages((prev) => [
        ...prev,
        {
          id: createId("err"),
          role: "error",
          text: "Paste code into the left viewport or enter a prompt below first.",
        },
      ]);
      return;
    }

    if (activeMode === "talk" && !trimmedPrompt) {
      setMessages((prev) => [
        ...prev,
        {
          id: createId("err"),
          role: "error",
          text: "Enter a question below to chat with Cester.",
        },
      ]);
      return;
    }

    const effectivePrompt =
      trimmedPrompt || "Analyze this code for bugs, edge cases, and tests.";

    const usePublicCodetalk =
      activeMode === "codetalk" && !session.authenticated;

    if (usePublicCodetalk && guestLimitExceeded) {
      handleLogin();
      return;
    }

    const modeLabel =
      activeMode === "codetalk"
        ? usePublicCodetalk
          ? "Guest Preview"
          : "Code Analysis"
        : "Quick Q&A";

    const userMsg = {
      id: createId("you"),
      role: "you",
      text:
        activeMode === "codetalk" && trimmedCode
          ? `${effectivePrompt}  [code: ${trimmedCode.split("\n").length} lines]`
          : effectivePrompt,
      modeLabel,
    };

    const agentMsgId = createId("agent");
    const agentMsg = {
      id: agentMsgId,
      role: "agent",
      text: "",
      modeLabel,
      streaming: true,
    };

    setMessages((prev) => [...prev, userMsg, agentMsg]);
    setPrompt("");
    setStreaming(true);

    const controller = new AbortController();
    abortRef.current = controller;

    try {
      let result;
      if (activeMode === "codetalk") {
        const streamFn = usePublicCodetalk
          ? streamPublicCodeTalk
          : streamCodeTalk;
        result = await streamFn(
          { code, userInput: effectivePrompt },
          (accumulated) => {
            setMessages((prev) =>
              prev.map((m) =>
                m.id === agentMsgId ? { ...m, text: accumulated } : m
              )
            );
          },
          { signal: controller.signal }
        );
      } else {
        result = await streamTalk(
          effectivePrompt,
          (accumulated) => {
            setMessages((prev) =>
              prev.map((m) =>
                m.id === agentMsgId ? { ...m, text: accumulated } : m
              )
            );
          },
          { signal: controller.signal }
        );
      }

      setLastLatencyMs(result.durationMs);
      setMessages((prev) =>
        prev.map((m) =>
          m.id === agentMsgId
            ? {
                ...m,
                text: m.text || result.text || "Completed with empty output.",
                streaming: false,
              }
            : m
        )
      );
      if (session.authenticated) {
        loadSummary();
      }
    } catch (err) {
      if (err?.name === "AbortError") {
        setMessages((prev) =>
          prev.map((m) =>
            m.id === agentMsgId
              ? {
                  ...m,
                  text: (m.text ? m.text + "\n\n" : "") + "[stream stopped]",
                  streaming: false,
                }
              : m
          )
        );
      } else {
        const isPublicLimit =
          err instanceof ApiError && err.code === "PUBLIC_LIMIT_EXCEEDED";
        const isAuth =
          err instanceof ApiError &&
          (err.code === "AUTH_REQUIRED" || isPublicLimit);

        setMessages((prev) =>
          prev
            .filter((m) => m.id !== agentMsgId || m.text)
            .map((m) => (m.id === agentMsgId ? { ...m, streaming: false } : m))
            .concat({
              id: createId("err"),
              role: "error",
              text: err?.message || "Request failed. Please try again.",
              authPrompt: isAuth,
            })
        );

        if (isPublicLimit) {
          setGuestLimitExceeded(true);
          setLimitErrorMessage(err.message);
          try {
            window.open(
              err.loginUrl || getOAuthLoginUrl(),
              "cester_oauth2",
              "width=540,height=680,noopener=false"
            );
          } catch {
            // Popup blocked; ForceLoginModal remains visible to complete login
          }
        }
      }
    } finally {
      abortRef.current = null;
      setStreaming(false);
    }
  };

  const handleLoadIntoCanvas = (item) => {
    if (item.codeSnippet) setCode(item.codeSnippet);
    const loadedMessages = [
      {
        id: createId("sys"),
        role: "system",
        text: `loaded snapshot ${item.activityId?.slice(0, 8) || ""}`,
      },
    ];
    if (item.userPrompt) {
      loadedMessages.push({
        id: createId("you"),
        role: "you",
        text: item.userPrompt,
      });
    }
    if (item.aiResponse) {
      loadedMessages.push({
        id: createId("agent"),
        role: "agent",
        text: item.aiResponse,
      });
    }
    setMessages(loadedMessages);
    document.getElementById("hero")?.scrollIntoView({ behavior: "smooth" });
  };

  const handleTryFeature = (card) => {
    if (card.mode === "history") {
      document.getElementById("history")?.scrollIntoView({ behavior: "smooth" });
      return;
    }
    setMode(card.mode === "talk" ? "talk" : "codetalk");
    if (card.sampleCode !== undefined) setCode(card.sampleCode);
    if (card.samplePrompt) setPrompt(card.samplePrompt);
    document.getElementById("hero")?.scrollIntoView({ behavior: "smooth" });
  };

  const handleLoadSample = (sample) => {
    setMode(sample.mode === "talk" ? "talk" : "codetalk");
    setCode(sample.code || "");
    setPrompt(sample.prompt || "");
    document.getElementById("hero")?.scrollIntoView({ behavior: "smooth" });
  };

  const handleFocusWorkbench = () => {
    editorRef.current?.focus();
  };

  return (
    <div className="min-h-screen bg-[#000000] text-[#FFFFFF]">
      <Navbar
        session={session}
        onCheckSession={checkSession}
        onLogin={handleLogin}
        onFocusWorkbench={handleFocusWorkbench}
      />

      {/* HERO + SPLIT WORKBENCH */}
      <header id="hero" className="relative pt-16 pb-20 overflow-hidden">
        <div
          aria-hidden="true"
          className="hero-grain pointer-events-none absolute inset-0"
        />

        <div className="relative max-w-[1200px] mx-auto px-6">
          <p className="font-mono-code text-[12px] tracking-[1px] uppercase text-[#0099FF]">
            Introducing Cester · Conversational Code Testing
          </p>
          <h1 className="font-display font-medium text-[36px] sm:text-[54px] leading-[1] tracking-[-2.2px] max-w-[820px] mt-3">
            Paste your code.
            <br />
            Let Cester test the rest.
          </h1>
          <p className="text-[#999999] text-[15px] sm:text-[16px] leading-[1.6] max-w-[660px] mt-4">
            We&apos;ve built Cester to analyze, debug, and test code in a
            conversational way. The dialogue format makes it possible for Cester
            to answer follow-up questions, uncover edge cases, and generate
            reliable unit tests.
          </p>

          <div className="mt-7 flex items-center gap-3.5 flex-wrap">
            <button
              type="button"
              onClick={handleFocusWorkbench}
              className="bg-[#DEDEDE] text-[#000000] rounded-[10px] h-[34px] px-4 text-[14px] font-medium font-body inline-flex items-center cursor-pointer hover:opacity-[0.6386] void-transition"
            >
              Try Cester
            </button>
            <a
              href="#features"
              className="bg-[#000000] text-[#FFFFFF] border border-[#767676] rounded-[10px] h-[34px] px-4 text-[14px] font-medium font-body inline-flex items-center hover:opacity-[0.6355] void-transition"
            >
              Explore Features
            </a>

            <div className="sm:ml-auto sm:text-right font-mono-code text-[12px] text-[#999999]">
              {session.authenticated ? (
                <>
                  {session.welcomeText}
                  <br />
                  <b className="text-white text-[14px]">
                    {summary?.tokenLeft ?? "—"}
                  </b>{" "}
                  credits left
                </>
              ) : (
                <>
                  Guest preview · ACTIVE
                  <br />
                  <b className="text-white text-[14px]">
                    {guestLimitExceeded ? "Limit reached" : "3 Free preview"}
                  </b>{" "}
                  · Sign in for saved sessions
                </>
              )}
            </div>
          </div>

          <SplitWorkbench
            code={code}
            onCodeChange={setCode}
            prompt={prompt}
            onPromptChange={setPrompt}
            mode={mode}
            onModeChange={setMode}
            messages={messages}
            streaming={streaming}
            authenticated={session.authenticated}
            guestLimitExceeded={guestLimitExceeded}
            onSubmit={() => handleSubmitWorkbench()}
            onStop={handleStopStream}
            onClearChat={() => setMessages(INITIAL_MESSAGES)}
            onLogin={handleLogin}
            editorRef={editorRef}
          />
        </div>
      </header>

      <TelemetryBento
          summary={summary}
          session={session}
          lastLatencyMs={lastLatencyMs}
          onRefreshSummary={loadSummary}
          loadingSummary={loadingSummary}
      />

      <FeatureCards onTryFeature={handleTryFeature} />

      <ChatGptEditorialSections onLoadSample={handleLoadSample} />

      <HistoryInspector
        chatHistory={chatHistory}
        activities={activities}
        loading={loadingHistory}
        onRefresh={loadHistory}
        onLoadIntoCanvas={handleLoadIntoCanvas}
      />

      <Footer authenticated={session.authenticated} />

      <ForceLoginModal
        open={!session.authenticated && guestLimitExceeded}
        message={limitErrorMessage}
        checkingSession={session.checking}
        onLogin={handleLogin}
        onCheckSession={checkSession}
      />
    </div>
  );
}
