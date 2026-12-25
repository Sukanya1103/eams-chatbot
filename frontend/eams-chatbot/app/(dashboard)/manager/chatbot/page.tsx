// app/(dashboard)/manager/chatbot/page.tsx

import ChatWindow from "@/components/chatbot/ChatWindow";
import ChatbotBackButton from "@/components/chatbot/ChatbotBackButton";

export default function ManagerChatbotPage() {
  return (
    <div>
      <div className="flex items-start justify-between gap-4">
        <div>
          <h1 className="text-xl font-semibold text-slate-900">Assistant</h1>
          <p className="mt-1 text-sm text-slate-500">
            Ask about your team&apos;s attendance and leave status.
          </p>
        </div>
        <ChatbotBackButton fallbackHref="/manager" />
      </div>
      <div className="mt-6">
        <ChatWindow placeholder="e.g. Who on my team is out this week?" />
      </div>
    </div>
  );
}
