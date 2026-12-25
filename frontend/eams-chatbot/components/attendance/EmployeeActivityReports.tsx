"use client";

import { useMemo, useState } from "react";
import type { AttendanceResponse } from "@/types/attendance";

export default function EmployeeActivityReports({ records }: { records: AttendanceResponse[] }) {
  const [employeeId, setEmployeeId] = useState("ALL");
  const employees = useMemo(() => [...new Map(records.map((record) => [record.employeeId, record.employeeName])).entries()].sort((a, b) => a[1].localeCompare(b[1])), [records]);
  const filtered = useMemo(() => [...records].filter((record) => employeeId === "ALL" || record.employeeId === employeeId).sort((a, b) => b.date.localeCompare(a.date)), [employeeId, records]);
  const totals = useMemo(() => {
    const byEmployee = new Map<string, { name: string; days: number; seconds: number }>();
    for (const record of filtered) {
      const current = byEmployee.get(record.employeeId) ?? { name: record.employeeName, days: 0, seconds: 0 };
      current.days += 1;
      current.seconds += record.totalWorkedSeconds ?? 0;
      byEmployee.set(record.employeeId, current);
    }
    return [...byEmployee.entries()].map(([id, value]) => ({ id, ...value, average: value.days ? Math.round(value.seconds / value.days) : 0 })).sort((a, b) => a.name.localeCompare(b.name));
  }, [filtered]);

  function download(employee?: { id: string; name: string }) {
    const selected = employee ? records.filter((record) => record.employeeId === employee.id) : records;
    const rows = [["Employee", "Employee ID", "Date", "Status", "Check in", "Check out", "Worked seconds"], ...selected.map((record) => [record.employeeName, record.employeeId, record.date, record.status, record.checkIn ?? "", record.checkOut ?? "", String(record.totalWorkedSeconds ?? 0)])];
    const csv = rows.map((row) => row.map((value) => `"${String(value).replaceAll('"', '""')}"`).join(",")).join("\r\n");
    const url = URL.createObjectURL(new Blob([csv], { type: "text/csv;charset=utf-8" }));
    const link = document.createElement("a");
    link.href = url;
    link.download = employee ? `timesheet-${safeName(employee.name)}.csv` : "eams-timesheets.csv";
    link.click();
    URL.revokeObjectURL(url);
  }

  return <div className="mt-6 space-y-6">
    <section className="grid gap-4 sm:grid-cols-3">
      <Metric label="Attendance records" value={filtered.length} detail={employeeId === "ALL" ? "All employees" : "Selected employee"} />
      <Metric label="Employees with records" value={totals.length} detail="In the selected view" />
      <Metric label="Hours recorded" value={(filtered.reduce((sum, record) => sum + (record.totalWorkedSeconds ?? 0), 0) / 3600).toFixed(1)} detail="Summed from attendance sessions" />
    </section>
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-md">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div><h2 className="font-bold text-[#1F2937]">Employee performance summary</h2><p className="mt-1 text-xs text-[#64748B]">Based on recorded attendance duration.</p></div>
        <div className="flex flex-wrap gap-2"><select aria-label="Select employee for timesheet" value={employeeId} onChange={(event) => setEmployeeId(event.target.value)} className="rounded-lg border border-slate-300 px-3 py-2 text-sm"><option value="ALL">All employees</option>{employees.map(([id, name]) => <option key={id} value={id}>{name}</option>)}</select><button onClick={() => download(employeeId === "ALL" ? undefined : { id: employeeId, name: employees.find(([id]) => id === employeeId)?.[1] ?? "employee" })} disabled={!filtered.length} className="rounded-lg bg-[#3B82F6] px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">Download {employeeId === "ALL" ? "all timesheets" : "timesheet"}</button></div>
      </div>
      {totals.length ? <div className="mt-5 overflow-x-auto"><table className="w-full min-w-[520px] text-left text-sm"><thead className="bg-[#F4F7FA] text-xs font-semibold uppercase text-slate-600"><tr><th className="px-4 py-3">Employee</th><th className="px-4 py-3">Days recorded</th><th className="px-4 py-3">Total hours</th><th className="px-4 py-3">Average hours / day</th><th className="px-4 py-3">Timesheet</th></tr></thead><tbody className="divide-y divide-slate-200">{totals.map((employee) => <tr key={employee.id}><td className="px-4 py-3 font-semibold text-[#1F2937]">{employee.name}</td><td className="px-4 py-3">{employee.days}</td><td className="px-4 py-3">{(employee.seconds / 3600).toFixed(1)}</td><td className="px-4 py-3">{(employee.average / 3600).toFixed(1)}</td><td className="px-4 py-3"><button onClick={() => download(employee)} className="text-sm font-semibold text-[#3B82F6] hover:text-[#24445F]">Download CSV</button></td></tr>)}</tbody></table></div> : <p className="mt-5 rounded-xl bg-[#F4F7FA] p-6 text-center text-sm text-[#64748B]">No attendance records are available for this view.</p>}
    </section>
    <section className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-md">
      <h2 className="px-5 pt-5 font-bold text-[#1F2937]">Daily activity</h2>
      {filtered.length ? <table className="mt-4 w-full min-w-[700px] text-left text-sm"><thead className="bg-[#F4F7FA] text-xs font-semibold uppercase text-slate-600"><tr><th className="px-4 py-3">Date</th><th className="px-4 py-3">Employee</th><th className="px-4 py-3">Check in</th><th className="px-4 py-3">Check out</th><th className="px-4 py-3">Duration</th><th className="px-4 py-3">Status</th></tr></thead><tbody className="divide-y divide-slate-200">{filtered.map((record) => <tr key={record.attendanceId}><td className="px-4 py-3">{record.date}</td><td className="px-4 py-3 font-medium">{record.employeeName}</td><td className="px-4 py-3">{time(record.checkIn)}</td><td className="px-4 py-3">{time(record.checkOut)}</td><td className="px-4 py-3">{hours(record.totalWorkedSeconds ?? 0)}</td><td className="px-4 py-3">{record.status}</td></tr>)}</tbody></table> : <p className="p-6 text-sm text-[#64748B]">No daily activity records found.</p>}
    </section>
  </div>;
}

function Metric({ label, value, detail }: { label: string; value: number | string; detail: string }) { return <article className="rounded-2xl border border-slate-200 bg-white p-5 shadow-md"><p className="text-sm text-[#64748B]">{label}</p><p className="mt-3 text-2xl font-bold text-[#24445F]">{value}</p><p className="mt-1 text-xs text-[#64748B]">{detail}</p></article>; }
function time(value?: string) { return value ? new Intl.DateTimeFormat("en-IN", { hour: "numeric", minute: "2-digit", timeZone: "Asia/Kolkata" }).format(new Date(value)) : "—"; }
function hours(seconds: number) { return `${Math.floor(seconds / 3600)}h ${Math.floor((seconds % 3600) / 60)}m`; }
function safeName(value: string) { return value.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "") || "employee"; }
