"use client";

import { useState } from "react";
import { usePathname, useRouter } from "next/navigation";
import ChatWindow from "./ChatWindow";

const ROLE_SEGMENTS = new Set(["admin", "hr", "manager", "employee"]);

export default function ChatLauncher() {
  const [isOpen, setIsOpen] = useState(false);
  const pathname = usePathname();
  const router = useRouter();

  // Hide the floating launcher when the user is already on the dedicated full-page chatbot.
  if (pathname?.endsWith("/chatbot")) {
    return null;
  }

  const firstSegment = pathname?.split("/")[1] ?? "";
  const chatbotPath = ROLE_SEGMENTS.has(firstSegment)
    ? `/${firstSegment}/chatbot`
    : null;

  function handleMaximize() {
    if (!chatbotPath) return;
    setIsOpen(false);
    router.push(chatbotPath);
  }

  return (
    <div className="fixed bottom-5 right-5 z-50 sm:bottom-7 sm:right-7">
      {isOpen && (
        <section className="absolute bottom-16 right-0 w-[min(24rem,calc(100vw-2.5rem))] overflow-hidden rounded-2xl border border-blue-200 bg-white shadow-2xl shadow-slate-900/15">
          <header className="flex items-center justify-between bg-[#24445F] px-4 py-3 text-white">
            <div><p className="text-sm font-bold">EAMS Assistant</p><p className="text-[11px] text-blue-100">Secure workplace support</p></div>
            <div className="flex items-center gap-1">
              {chatbotPath && (
                <button
                  type="button"
                  onClick={handleMaximize}
                  aria-label="Open full chatbot page"
                  title="Open full page"
                  className="rounded-md p-1.5 leading-none hover:bg-[#3B82F6]"
                >
                  <svg
                    aria-hidden="true"
                    className="h-4 w-4"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    strokeWidth="2"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                  >
                    <path d="M15 3h6v6" />
                    <path d="M9 21H3v-6" />
                    <path d="M21 3l-7 7" />
                    <path d="M3 21l7-7" />
                  </svg>
                </button>
              )}
              <button type="button" onClick={() => setIsOpen(false)} aria-label="Close assistant" className="rounded-md px-2 py-1 text-lg leading-none hover:bg-[#3B82F6]">×</button>
            </div>
          </header>
          <ChatWindow compact />
        </section>
      )}
      <button type="button" onClick={() => setIsOpen((open) => !open)} aria-label={isOpen ? "Close assistant" : "Open assistant"} className="grid h-14 w-14 place-items-center rounded-full bg-[#3B82F6] text-xl text-white shadow-lg shadow-slate-900/15 transition hover:scale-105 hover:bg-[#24445F] focus:outline-none focus:ring-4 focus:ring-blue-200">
        {isOpen ? "×" : "◌"}
      </button>
    </div>
  );
}
