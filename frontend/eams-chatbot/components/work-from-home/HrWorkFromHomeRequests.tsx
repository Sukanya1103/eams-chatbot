"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { reviewWorkFromHome } from "@/lib/api/workFromHome";
import type { WorkFromHomeRequest } from "@/types/workFromHome";

export default function HrWorkFromHomeRequests({ requests }: { requests: WorkFromHomeRequest[] }) {
  const router = useRouter();
  const [comments, setComments] = useState<Record<string, string>>({});
  const [busyId, setBusyId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function review(request: WorkFromHomeRequest, approve: boolean) {
    setBusyId(request.id);
    setError(null);
    try {
      await reviewWorkFromHome(request.id, approve, comments[request.id]);
      router.refresh();
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Request could not be reviewed.");
    } finally {
      setBusyId(null);
    }
  }

  if (!requests.length) return <div className="mt-6 rounded-2xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-[#64748B]">No work-from-home requests have been submitted.</div>;

  return <div className="mt-6 overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-md">
    {error && <p role="alert" className="m-4 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">{error}</p>}
    <table className="w-full min-w-[850px] text-left text-sm">
      <thead className="bg-[#F4F7FA] text-xs font-semibold uppercase tracking-wide text-slate-600"><tr><th className="px-4 py-3">Employee</th><th className="px-4 py-3">Dates</th><th className="px-4 py-3">Reason</th><th className="px-4 py-3">Status</th><th className="px-4 py-3">Review</th></tr></thead>
      <tbody className="divide-y divide-slate-200 text-slate-700">{requests.map((request) => <tr key={request.id}>
        <td className="px-4 py-4"><p className="font-semibold text-[#1F2937]">{request.employeeName}</p><p className="mt-1 text-xs text-slate-500">{request.employeeId}</p></td>
        <td className="px-4 py-4">{dateLabel(request.startDate)}{request.endDate !== request.startDate ? ` – ${dateLabel(request.endDate)}` : ""}</td>
        <td className="max-w-xs px-4 py-4"><p>{request.reason}</p>{request.remarks && <p className="mt-1 text-xs text-[#64748B]">{request.remarks}</p>}{request.reviewerComments && <p className="mt-1 text-xs text-[#24445F]">Review: {request.reviewerComments}</p>}</td>
        <td className="px-4 py-4"><span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${request.status === "APPROVED" ? "bg-green-50 text-green-700" : request.status === "REJECTED" ? "bg-red-50 text-red-700" : "bg-amber-50 text-amber-700"}`}>{request.status}</span></td>
        <td className="px-4 py-4">{request.status === "PENDING" ? <div className="flex min-w-48 flex-col gap-2"><input aria-label={`Review comments for ${request.employeeName}`} maxLength={1000} value={comments[request.id] ?? ""} onChange={(event) => setComments((current) => ({ ...current, [request.id]: event.target.value }))} placeholder="Optional review note" className="rounded-lg border border-slate-300 px-3 py-2 text-xs outline-none focus:border-[#3B82F6]" /><div className="flex gap-2"><button disabled={busyId === request.id} onClick={() => review(request, true)} className="rounded-lg bg-[#3B82F6] px-3 py-2 text-xs font-semibold text-white disabled:opacity-50">Approve</button><button disabled={busyId === request.id} onClick={() => review(request, false)} className="rounded-lg border border-slate-300 px-3 py-2 text-xs font-semibold text-[#24445F] disabled:opacity-50">Reject</button></div></div> : <span className="text-xs text-[#64748B]">Reviewed</span>}</td>
      </tr>)}</tbody>
    </table>
  </div>;
}

function dateLabel(value: string) {
  return new Intl.DateTimeFormat("en-IN", { day: "numeric", month: "short", year: "numeric", timeZone: "UTC" }).format(new Date(`${value}T00:00:00Z`));
}
