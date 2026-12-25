// app/(dashboard)/employee/chatbot/page.tsx

import ChatWindow from "@/components/chatbot/ChatWindow";
import ChatbotBackButton from "@/components/chatbot/ChatbotBackButton";

export default function EmployeeChatbotPage() {
  return (
    <div className="mx-auto max-w-5xl">
      <header className="flex items-start justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-6 text-[#1F2937] shadow-lg">
        <div>
          <p className="text-xs font-bold uppercase tracking-[.16em] text-[#3B82F6]">Employee support</p>
          <h1 className="mt-2 text-2xl font-bold">EAMS Assistant</h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Ask about your own attendance, leave balance, or salary.
          </p>
        </div>
        <ChatbotBackButton fallbackHref="/employee" />
      </header>
      <div className="mt-5 overflow-hidden rounded-2xl border border-slate-200 bg-white p-2 shadow-lg">
        <ChatWindow employeeTheme placeholder="e.g. How many leave days do I have left?" />
      </div>
    </div>
  );
}
