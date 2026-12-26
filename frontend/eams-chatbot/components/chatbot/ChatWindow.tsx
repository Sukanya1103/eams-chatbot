// components/chatbot/ChatWindow.tsx
// The one chat UI, reused unchanged across Admin/HR/Manager/Employee.

"use client";

import { useState, useRef, useEffect, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import {
  askChatbot,
  cancelChatbotAction,
  confirmChatbotAction,
} from "@/lib/api/chatbot";
import type { ChatMessage } from "@/types/chat";
import ChatMessageContent, { ActionConfirmationCard } from "./ChatMessageContent";
import RegisterEmployeeChatCard from "./RegisterEmployeeChatCard";
import EditEmployeeChatCard from "./EditEmployeeChatCard";
import type { EmployeeResponse } from "@/types/employee";

export const CHAT_HISTORY_STORAGE_PREFIX = "eams-chatbot-history-v1";
const MAX_STORED_MESSAGES = 40;

function loadStoredMessages(storageKey: string): ChatMessage[] {
  if (typeof window === "undefined") return [];
  try {
    const raw = window.localStorage.getItem(storageKey);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [];
    return parsed
      .filter(
        (m): m is ChatMessage =>
          Boolean(m) &&
          typeof m.id === "string" &&
          (m.role === "user" || m.role === "assistant") &&
          typeof m.content === "string"
      )
      .slice(-MAX_STORED_MESSAGES);
  } catch {
    return [];
  }
}

async function resolveStorageKey(): Promise<string | null> {
  try {
    const res = await fetch("/api/employees/me", { cache: "no-store" });
    if (!res.ok) return null;
    const profile = await res.json();
    const id =
      typeof profile?.email === "string" && profile.email.trim()
        ? profile.email.trim().toLowerCase()
        : typeof profile?.employeeId === "string" && profile.employeeId.trim()
          ? profile.employeeId.trim()
          : null;
    return id ? `${CHAT_HISTORY_STORAGE_PREFIX}:${id}` : null;
  } catch {
    return null;
  }
}

export default function ChatWindow({
  placeholder = "Ask about attendance, leaves, or salary…",
  compact = false,
  employeeTheme = true,
}: {
  placeholder?: string;
  compact?: boolean;
  employeeTheme?: boolean;
}) {
  const router = useRouter();
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [storageKey, setStorageKey] = useState<string | null>(null);
  const [input, setInput] = useState("");
  const [isSending, setIsSending] = useState(false);
  const [actingConfirmationId, setActingConfirmationId] = useState<string | null>(null);
  const bottomRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    let active = true;
    resolveStorageKey().then((key) => {
      if (!active || !key) return;
      setStorageKey(key);
      setMessages(loadStoredMessages(key));
    });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (!storageKey) return;
    try {
      window.localStorage.setItem(
        storageKey,
        JSON.stringify(messages.slice(-MAX_STORED_MESSAGES))
      );
    } catch {
      // Ignore storage quota errors
    }
  }, [messages, storageKey]);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages]);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const query = input.trim();
    if (!query || isSending) return;

    const recentHistory = messages.slice(-6).map(({ role, content }) => ({ role, content }));
    const userMessage: ChatMessage = { id: crypto.randomUUID(), role: "user", content: query };
    setMessages((prev) => [...prev, userMessage]);
    setInput("");
    setIsSending(true);

    try {
      const response = await askChatbot(query, recentHistory);
      setMessages((prev) => [
        ...prev,
        {
          id: crypto.randomUUID(),
          role: "assistant",
          content: response.answer,
          responseType: response.responseType,
          pendingAction: response.pendingAction ?? null,
          actionResult: response.actionResult ?? null,
          editEmployee: response.editEmployee ?? null,
        },
      ]);
    } catch (err) {
      setMessages((prev) => [
        ...prev,
        {
          id: crypto.randomUUID(),
          role: "assistant",
          content: err instanceof Error ? err.message : "Something went wrong.",
          responseType: "TEXT",
        },
      ]);
    } finally {
      setIsSending(false);
    }
  }

  async function handleConfirm(confirmationId: string, remarks?: string) {
    if (actingConfirmationId) return;
    setActingConfirmationId(confirmationId);
    try {
      const result = await confirmChatbotAction(confirmationId, remarks);
      setMessages((prev) => [
        ...prev.map((m) =>
          m.pendingAction?.confirmationId === confirmationId
            ? { ...m, pendingAction: { ...m.pendingAction, status: "EXECUTED" } }
            : m
        ),
        {
          id: crypto.randomUUID(),
          role: "assistant",
          content: result.answer,
          responseType: result.responseType ?? "ACTION_RESULT",
          actionResult: result.actionResult ?? null,
        },
      ]);
      router.refresh();
    } catch (err) {
      setMessages((prev) => [
        ...prev,
        {
          id: crypto.randomUUID(),
          role: "assistant",
          content: err instanceof Error ? err.message : "Could not complete that action.",
          responseType: "TEXT",
        },
      ]);
    } finally {
      setActingConfirmationId(null);
    }
  }

  async function handleCancel(confirmationId: string) {
    if (actingConfirmationId) return;
    setActingConfirmationId(confirmationId);
    try {
      const result = await cancelChatbotAction(confirmationId);
      setMessages((prev) => [
        ...prev.map((m) =>
          m.pendingAction?.confirmationId === confirmationId
            ? { ...m, pendingAction: { ...m.pendingAction, status: "CANCELLED" } }
            : m
        ),
        {
          id: crypto.randomUUID(),
          role: "assistant",
          content: result.answer,
          responseType: result.responseType ?? "ACTION_RESULT",
          actionResult: result.actionResult ?? null,
        },
      ]);
    } catch (err) {
      setMessages((prev) => [
        ...prev,
        {
          id: crypto.randomUUID(),
          role: "assistant",
          content: err instanceof Error ? err.message : "Could not cancel that action.",
          responseType: "TEXT",
        },
      ]);
    } finally {
      setActingConfirmationId(null);
    }
  }

  function handleClear() {
    if (isSending || actingConfirmationId) return;
    setMessages([]);
    if (storageKey) {
      try {
        window.localStorage.removeItem(storageKey);
      } catch {
        // Ignore storage errors
      }
    }
  }

  return (
    <div className={`flex flex-col ${employeeTheme ? "bg-white text-[#1F2937]" : "bg-white"} ${compact ? "h-[26rem]" : `h-[70vh] min-h-[28rem] lg:h-[calc(100vh-14rem)] rounded-xl ${employeeTheme ? "border border-slate-200 shadow-sm" : "border border-blue-100 shadow-sm"}`}`}>
      <div className="flex-1 space-y-4 overflow-y-auto p-5">
        {messages.length === 0 && (
          <p className="text-sm text-[#64748B]">
            Ask a question or give a command (e.g., show attendance charts, view pending leaves, or request/approve leave) — actions always ask for your confirmation first.
          </p>
        )}

        {messages.map((m) => (
          <div key={m.id} className={`flex ${m.role === "user" ? "justify-end" : "justify-start"}`}>
            <div
              className={`${m.role === "assistant" ? "max-w-[92%]" : "max-w-[80%]"} rounded-lg px-4 py-2 text-sm leading-relaxed ${
                m.role === "user"
                  ? "whitespace-pre-wrap break-words bg-[#3B82F6] text-white"
                  : employeeTheme ? "border border-slate-200 bg-[#F4F7FA] text-[#1F2937]" : "bg-blue-50 text-slate-900"
              }`}
            >
              {m.role === "assistant" ? (
                <>
                  <ChatMessageContent content={m.content} />
                  {m.responseType === "REGISTER_EMPLOYEE_FORM" && (
                    <RegisterEmployeeChatCard
                      onRegistered={(employee: EmployeeResponse) => {
                        setMessages((prev) => [
                          ...prev,
                          {
                            id: crypto.randomUUID(),
                            role: "assistant",
                            content: `Done! **${employee.name}** (${employee.email}) has been added to **${employee.department}** as **${employee.designation}** (${employee.role}).`,
                            responseType: "ACTION_RESULT",
                          },
                        ]);
                        router.refresh();
                      }}
                    />
                  )}
                  {m.responseType === "EDIT_EMPLOYEE_FORM" && m.editEmployee && (
                    <EditEmployeeChatCard
                      employee={m.editEmployee}
                      onUpdated={(updated: EmployeeResponse) => {
                        setMessages((prev) => [
                          ...prev,
                          {
                            id: crypto.randomUUID(),
                            role: "assistant",
                            content: `Done! **${updated.name}**'s profile has been updated (Department: **${updated.department}**, Designation: **${updated.designation}**, Role: **${updated.role}**).`,
                            responseType: "ACTION_RESULT",
                          },
                        ]);
                        router.refresh();
                      }}
                    />
                  )}
                  {m.pendingAction && (
                    <ActionConfirmationCard
                      action={m.pendingAction}
                      disabled={actingConfirmationId === m.pendingAction.confirmationId}
                      onConfirm={handleConfirm}
                      onCancel={handleCancel}
                    />
                  )}
                </>
              ) : (
                m.content
              )}
            </div>
          </div>
        ))}

        {isSending && (
          <div className="flex justify-start">
            <div className={`max-w-[75%] rounded-lg px-4 py-2 text-sm text-[#64748B] ${employeeTheme ? "bg-[#F4F7FA]" : "bg-blue-50"}`}>
              Thinking…
            </div>
          </div>
        )}

        <div ref={bottomRef} />
      </div>

      <form onSubmit={handleSubmit} className={`flex gap-2 border-t p-4 ${employeeTheme ? "border-slate-200" : "border-blue-100"}`}>
        <input
          value={input}
          onChange={(e) => setInput(e.target.value)}
          placeholder={placeholder}
          className={`${employeeTheme ? "min-w-0 " : ""}flex-1 rounded-lg border px-3 py-2 text-sm focus:outline-none focus:ring-2 ${employeeTheme ? "border-slate-300 bg-white text-[#1F2937] placeholder:text-slate-500 focus:border-blue-500 focus:ring-blue-100" : "border-blue-200 text-slate-900 focus:border-blue-500 focus:ring-blue-100"}`}
        />
        <button
          type="submit"
          disabled={isSending || !input.trim()}
          className={`rounded-lg px-4 py-2 text-sm font-medium text-white disabled:opacity-50 ${employeeTheme ? "bg-[#3B82F6] font-semibold hover:brightness-110 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-300" : "bg-[#3B82F6] hover:bg-[#24445F]"}`}
        >
          Send
        </button>
        {messages.length > 0 && (
          <button
            type="button"
            onClick={handleClear}
            disabled={isSending || Boolean(actingConfirmationId)}
            className="rounded-lg border border-slate-300 px-3 py-2 text-xs font-medium text-[#64748B] hover:bg-slate-50 disabled:opacity-50"
          >
            Clear
          </button>
        )}
      </form>
    </div>
  );
}
