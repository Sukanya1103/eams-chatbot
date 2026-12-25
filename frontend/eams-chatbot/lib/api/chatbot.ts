// lib/api/chatbot.ts

import type { AskChatbotResponse, ChatHistoryMessage } from "@/types/chat";

export async function askChatbot(
  query: string,
  history: ChatHistoryMessage[] = []
): Promise<AskChatbotResponse> {
  const res = await fetch("/api/chatbot/ask", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ query, history }),
  });

  const data = await res.json().catch(() => null);

  if (!res.ok) {
    throw new Error(
      data?.message ?? "The assistant couldn't process that. Try again."
    );
  }

  return data as AskChatbotResponse;
}

export async function confirmChatbotAction(
  confirmationId: string,
  remarks?: string
): Promise<AskChatbotResponse> {
  const res = await fetch("/api/chatbot/actions/confirm", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(
      remarks ? { confirmationId, remarks } : { confirmationId }
    ),
  });

  const data = await res.json().catch(() => null);
  if (!res.ok) {
    throw new Error(data?.message ?? "Failed to confirm the action.");
  }
  return data as AskChatbotResponse;
}

export async function cancelChatbotAction(
  confirmationId: string
): Promise<AskChatbotResponse> {
  const res = await fetch("/api/chatbot/actions/cancel", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ confirmationId }),
  });

  const data = await res.json().catch(() => null);
  if (!res.ok) {
    throw new Error(data?.message ?? "Failed to cancel the action.");
  }
  return data as AskChatbotResponse;
}
