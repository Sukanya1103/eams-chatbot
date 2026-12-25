import EmployeeFeaturePage from "../EmployeeFeaturePage";
import { cookies } from "next/headers";
import { AUTH_COOKIE_NAME } from "@/lib/auth/session";
import type { HrRecord } from "@/lib/server/hrRecords";

export default async function EmployeePoliciesPage() {
  const token = (await cookies()).get(AUTH_COOKIE_NAME)?.value;
  const response = token ? await fetch(`${process.env.BACKEND_URL ?? "http://localhost:8081"}/api/hr/records/public/policies`, { headers: { Authorization: `Bearer ${token}` }, cache: "no-store" }) : null;
  const policies: HrRecord[] = response?.ok ? await response.json() : [];
  return <EmployeeFeaturePage title="Company Policies" description="Current policies published by HR." emptyTitle="No policies" emptyDescription="HR has not published any active policies yet.">
    {policies.length ? <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">{policies.map((record, index) => <article key={record.id} className="rounded-xl border border-slate-200 bg-white p-5"><div className="flex items-start gap-3"><span className="grid h-9 w-9 shrink-0 place-items-center rounded-xl border border-blue-200 bg-blue-50 text-sm font-bold text-[#3B82F6]">{String(index + 1).padStart(2, "0")}</span><div><p className="text-xs font-semibold uppercase tracking-wide text-sky-700">{String(record.data.category ?? "Policy")}</p><h2 className="mt-1 font-semibold text-[#1F2937]">{String(record.data.title)}</h2><p className="mt-2 whitespace-pre-wrap text-sm leading-6 text-[#64748B]">{String(record.data.description ?? "")}</p></div></div></article>)}</div> : <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-600">No active policies have been published yet.</div>}
  </EmployeeFeaturePage>;
}
