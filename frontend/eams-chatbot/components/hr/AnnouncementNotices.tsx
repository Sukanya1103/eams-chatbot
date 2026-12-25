import type { HrRecord } from "@/lib/server/hrRecords";
import type { Role } from "@/types/user";

export default function AnnouncementNotices({ records, role, employeeId, department }: { records: HrRecord[]; role: Role; employeeId?: string; department?: string }) {
  const visible = records.filter((record) => {
    const visibility = String(record.data.visibility ?? "All Employees");
    const targets = Array.isArray(record.data.targets) ? record.data.targets.map(String) : [];
    return visibility === "All Employees" || visibility === "Managers" && role === "MANAGER" || visibility === "Departments" && !!department && targets.includes(department) || visibility === "Specific Employees" && !!employeeId && targets.includes(employeeId);
  });
  if (!visible.length) return null;
  return <aside className="mx-auto mb-4 max-w-7xl space-y-2">{visible.map((record) => <article key={record.id} className={`rounded-xl border p-4 ${record.data.priority === "Urgent" ? "border-red-200 bg-red-50" : record.data.priority === "Important" ? "border-amber-200 bg-amber-50" : "border-sky-200 bg-sky-50"}`}><p className="text-sm font-bold text-slate-900">{String(record.data.title)}</p><p className="mt-1 whitespace-pre-wrap text-sm text-slate-700">{String(record.data.body ?? "")}</p></article>)}</aside>;
}
