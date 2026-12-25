"use client";

import { Suspense, useState, type FormEvent } from "react";
import { useSearchParams } from "next/navigation";
import Link from "next/link";

export default function ResetPasswordPage() {
  return (
    <Suspense fallback={<main className="min-h-screen bg-[#F4F7FA]" />}>
      <ResetPasswordForm />
    </Suspense>
  );
}

function ResetPasswordForm() {
  const searchParams = useSearchParams();
  const token = searchParams.get("token") ?? "";

  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [success, setSuccess] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    if (!token) {
      setError("Reset token is missing from the link. Please request a new reset email.");
      return;
    }
    if (newPassword.length < 8) {
      setError("Password must be at least 8 characters long.");
      return;
    }
    if (newPassword !== confirmPassword) {
      setError("Passwords do not match.");
      return;
    }

    setIsSubmitting(true);
    try {
      const res = await fetch("/api/auth/reset-password", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ token, newPassword }),
      });
      const data = await res.json().catch(() => null);
      if (!res.ok) {
        setError(data?.message ?? "Failed to update password. The link may be invalid or expired.");
      } else {
        setSuccess(data?.message ?? "Your password has been updated successfully. You can now sign in.");
        setNewPassword("");
        setConfirmPassword("");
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
          <h1 className="mt-5 text-2xl font-bold">Set New Password</h1>
          <p className="mt-1.5 text-sm text-blue-100">
            Choose a strong password (minimum 8 characters) for your EAMS account.
          </p>
        </div>

        <form onSubmit={handleSubmit} className="space-y-5 px-8 py-7">
          {!success ? (
            <>
              <div>
                <label htmlFor="newPassword" className="block text-sm font-medium text-slate-700">
                  New password
                </label>
                <input
                  id="newPassword"
                  type="password"
                  required
                  minLength={8}
                  autoComplete="new-password"
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  placeholder="••••••••"
                  className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2.5 text-sm text-slate-900 focus:border-[#3B82F6] focus:outline-none focus:ring-2 focus:ring-blue-100"
                />
              </div>

              <div>
                <label htmlFor="confirmPassword" className="block text-sm font-medium text-slate-700">
                  Confirm new password
                </label>
                <input
                  id="confirmPassword"
                  type="password"
                  required
                  minLength={8}
                  autoComplete="new-password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  placeholder="••••••••"
                  className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2.5 text-sm text-slate-900 focus:border-[#3B82F6] focus:outline-none focus:ring-2 focus:ring-blue-100"
                />
              </div>

              {error && (
                <p role="alert" className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
                  {error}
                </p>
              )}

              <button
                type="submit"
                disabled={isSubmitting}
                className="w-full rounded-lg bg-[#3B82F6] px-3 py-2.5 text-sm font-semibold text-white transition hover:bg-[#24445F] disabled:opacity-50"
              >
                {isSubmitting ? "Updating password…" : "Update Password"}
              </button>
            </>
          ) : (
            <div className="space-y-4">
              <p role="status" className="rounded-lg border border-green-200 bg-green-50 px-3 py-3 text-sm text-green-800">
                {success}
              </p>
              <Link
                href="/login"
                className="block w-full rounded-lg bg-[#3B82F6] px-3 py-2.5 text-center text-sm font-semibold text-white transition hover:bg-[#24445F]"
              >
                Go to Sign in
              </Link>
            </div>
          )}

          {!success && (
            <p className="text-center text-sm text-slate-500">
              <Link href="/login" className="font-medium text-[#3B82F6] hover:underline">
                ← Back to Sign in
              </Link>
            </p>
          )}
        </form>
      </div>
    </main>
  );
}
