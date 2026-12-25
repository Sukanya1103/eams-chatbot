"use client";

import { useState, type FormEvent } from "react";
import Link from "next/link";

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    setMessage(null);
    setIsSubmitting(true);
    try {
      const res = await fetch("/api/auth/forgot-password", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email: email.trim() }),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) {
        setError(data?.message ?? "Could not process your request. Please try again.");
      } else {
        setMessage(
          data?.message ??
            "If an active account exists for that email, a password reset link has been sent."
        );
      }
    } catch {
      setError("Network error. Please try again.");
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <main className="relative flex min-h-screen items-center justify-center overflow-hidden bg-[#F4F7FA] px-4 py-10">
      <div className="absolute inset-x-0 top-0 h-2 bg-[#3B82F6]" />
      <div className="relative w-full max-w-md overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl shadow-slate-900/10">
        <div className="bg-[#24445F] px-8 py-7 text-white">
          <div className="grid h-11 w-11 place-items-center rounded-xl bg-white text-lg font-black text-[#24445F]">
            E
          </div>
          <h1 className="mt-5 text-2xl font-bold">Forgot Password</h1>
          <p className="mt-1.5 text-sm text-blue-100">
            Enter your registered work email and we&apos;ll send you a secure password reset link.
          </p>
        </div>

        <form onSubmit={handleSubmit} className="space-y-5 px-8 py-7">
          <div>
            <label htmlFor="email" className="block text-sm font-medium text-slate-700">
              Registered work email
            </label>
            <input
              id="email"
              type="email"
              required
              autoComplete="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@company.com"
              className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2.5 text-sm text-slate-900 focus:border-[#3B82F6] focus:outline-none focus:ring-2 focus:ring-blue-100"
            />
          </div>

          {error && (
            <p role="alert" className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
              {error}
            </p>
          )}
          {message && (
            <p role="status" className="rounded-lg border border-green-200 bg-green-50 px-3 py-2 text-sm text-green-800">
              {message}
            </p>
          )}

          <button
            type="submit"
            disabled={isSubmitting}
            className="w-full rounded-lg bg-[#3B82F6] px-3 py-2.5 text-sm font-semibold text-white transition hover:bg-[#24445F] disabled:opacity-50"
          >
            {isSubmitting ? "Sending link…" : "Send Reset Link"}
          </button>

          <p className="text-center text-sm text-slate-500">
            <Link href="/login" className="font-medium text-[#3B82F6] hover:underline">
              ← Back to Sign in
            </Link>
          </p>
        </form>
      </div>
    </main>
  );
}
