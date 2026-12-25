// app/(dashboard)/admin/chatbot/page.tsx

import ChatWindow from "@/components/chatbot/ChatWindow";
import ChatbotBackButton from "@/components/chatbot/ChatbotBackButton";

export default function AdminChatbotPage() {
  return (
    <div>
      <div className="flex items-start justify-between gap-4">
        <div>
          <h1 className="text-xl font-semibold text-slate-900">Assistant</h1>
          <p className="mt-1 text-sm text-slate-500">
            Ask about anyone in the company — attendance, leaves, salary, or headcount.
          </p>
        </div>
        <ChatbotBackButton fallbackHref="/admin" />
      </div>
      <div className="mt-6">
        <ChatWindow placeholder="e.g. Who's on leave today?" />
      </div>
    </div>
  );
}
