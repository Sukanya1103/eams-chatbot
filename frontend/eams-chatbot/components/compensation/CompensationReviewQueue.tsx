"use client";

import { useEffect, useState } from "react";
import type { CompensationRequest } from "@/types/compensation";

export default function CompensationReviewQueue() {
  const [requests, setRequests] = useState<CompensationRequest[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState<string | null>(null);

  useEffect(() => {
    fetch("/api/compensation/pending", { cache: "no-store" })
      .then(async (response) => {
        const body = await response.json().catch(() => null);
        if (!response.ok) throw new Error(body?.message ?? "Unable to load compensation requests");
        setRequests(Array.isArray(body) ? body : []);
      })
      .catch((caught: unknown) => setError(caught instanceof Error ? caught.message : "Unable to load compensation requests"))
      .finally(() => setLoading(false));
  }, []);

  async function review(request: CompensationRequest, approve: boolean) {
    setBusy(request.id);
    setError(null);
    try {
      const response = await fetch(`/api/compensation/${encodeURIComponent(request.id)}/${approve ? "approve" : "reject"}`, {
        method: "PATCH", headers: { "Content-Type": "application/json" }, body: JSON.stringify({}),
      });
      const body = await response.json().catch(() => null);
      if (!response.ok) throw new Error(body?.message ?? "Request review failed");
      setRequests((current) => current.filter((item) => item.id !== request.id));
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Request review failed");
    } finally {
      setBusy(null);
    }
  }

  if (loading) return <p className="mt-6 rounded-xl border border-slate-200 bg-white p-6 text-sm text-[#64748B]">Loading requests…</p>;
  return <section className="mt-6 overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-md">
    {error && <p role="alert" className="m-4 rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">{error}</p>}
    {requests.length ? <div className="overflow-x-auto"><table className="w-full min-w-[850px] text-left text-sm"><thead className="bg-[#F4F7FA] text-xs font-semibold uppercase text-slate-600"><tr><th className="px-4 py-3">Employee</th><th className="px-4 py-3">Work date</th><th className="px-4 py-3">Type</th><th className="px-4 py-3">Verified hours</th><th className="px-4 py-3">Reason</th><th className="px-4 py-3">Review</th></tr></thead><tbody className="divide-y divide-slate-200">{requests.map((request) => <tr key={request.id}><td className="px-4 py-4"><p className="font-semibold text-[#1F2937]">{request.employeeName}</p><p className="mt-1 text-xs text-slate-500">{request.employeeId}</p></td><td className="px-4 py-4">{request.workDate}</td><td className="px-4 py-4">{request.compensationType}</td><td className="px-4 py-4">{(request.verifiedWorkedMinutes / 60).toFixed(1)}</td><td className="max-w-xs px-4 py-4">{request.reason}</td><td className="px-4 py-4"><div className="flex gap-2"><button disabled={busy === request.id} onClick={() => review(request, true)} className="rounded-lg bg-[#3B82F6] px-3 py-2 text-xs font-semibold text-white disabled:opacity-50">Approve</button><button disabled={busy === request.id} onClick={() => review(request, false)} className="rounded-lg border border-slate-300 px-3 py-2 text-xs font-semibold text-[#24445F] disabled:opacity-50">Reject</button></div></td></tr>)}</tbody></table></div> : !error && <p className="p-8 text-center text-sm text-[#64748B]">No pending compensation requests.</p>}
  </section>;
}
