// app/(dashboard)/hr/chatbot/page.tsx

import ChatWindow from "@/components/chatbot/ChatWindow";
import ChatbotBackButton from "@/components/chatbot/ChatbotBackButton";

export default function HrChatbotPage() {
  return (
    <div>
      <div className="flex items-start justify-between gap-4">
        <div>
          <h1 className="text-xl font-semibold text-slate-900">Assistant</h1>
          <p className="mt-1 text-sm text-slate-500">
            Ask about any employee — attendance, leave balances, or payroll status.
          </p>
        </div>
        <ChatbotBackButton fallbackHref="/hr" />
      </div>
      <div className="mt-6">
        <ChatWindow placeholder="e.g. How many pending leave requests are there?" />
      </div>
    </div>
  );
}
