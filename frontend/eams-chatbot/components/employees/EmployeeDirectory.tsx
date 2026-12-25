"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import Link from "next/link";
import { deleteEmployee } from "@/lib/api/employees";
import type { EmployeeSummary } from "@/types/employee";
import { DEPARTMENTS, normalizeDepartment } from "@/lib/constants/departments";

export default function EmployeeDirectory({ employees, allowAdminRole = true }: { employees: EmployeeSummary[]; allowAdminRole?: boolean }) {
  const router = useRouter();
  const [query, setQuery] = useState("");
  const [role, setRole] = useState("ALL");
  const [department, setDepartment] = useState("ALL");
  const [error, setError] = useState<string | null>(null);
  const departments = [...new Set([...DEPARTMENTS, ...employees.map((employee) => normalizeDepartment(employee.department)).filter(Boolean)])];
  const filtered = employees.filter((employee) => {
    const matchesQuery = `${employee.name} ${employee.employeeId} ${employee.email}`.toLowerCase().includes(query.toLowerCase());
    return matchesQuery && (role === "ALL" || employee.role === role) && (department === "ALL" || normalizeDepartment(employee.department) === department);
  });

  async function remove(employee: EmployeeSummary) {
    if (!window.confirm(`Permanently delete ${employee.name}'s account and employee profile?`)) return;
    setError(null);
    try {
      await deleteEmployee(employee.employeeId);
      router.refresh();
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Could not delete employee.");
    }
  }

  return <>
    <div className="mt-6 flex flex-col gap-3 rounded-2xl border border-white/80 bg-white/50 p-4 backdrop-blur-xl sm:flex-row">
      <input aria-label="Search employees" value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Search name, email, or employee ID" className="min-w-0 flex-1 rounded-xl border border-slate-200 bg-white/70 px-3 py-2 text-sm outline-none focus:border-blue-300 focus:ring-2 focus:ring-blue-100" />
      <select aria-label="Filter by role" value={role} onChange={(event) => setRole(event.target.value)} className="rounded-xl border border-slate-200 bg-white/70 px-3 py-2 text-sm"><option value="ALL">All roles</option><option value="EMPLOYEE">Employee</option><option value="MANAGER">Manager</option><option value="HR">HR</option>{allowAdminRole && <option value="ADMIN">Admin</option>}</select>
      <select aria-label="Filter by department" value={department} onChange={(event) => setDepartment(event.target.value)} className="rounded-xl border border-slate-200 bg-white/70 px-3 py-2 text-sm"><option value="ALL">All departments</option>{departments.map((value) => <option key={value} value={value}>{value}</option>)}</select>
    </div>
    {filtered.length ? <div className="mt-4 overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-lg shadow-blue-950/[0.04]"><table className="w-full min-w-[980px] text-left text-sm">
      <thead className="bg-[#F4F7FA] text-xs font-bold uppercase tracking-wide text-slate-500"><tr><th className="px-5 py-3">Name / ID</th><th className="px-5 py-3">Email</th><th className="px-5 py-3">Role</th><th className="px-5 py-3">Department</th><th className="px-5 py-3">Designation</th><th className="px-5 py-3">Status</th><th className="px-5 py-3">Actions</th></tr></thead>
      <tbody className="divide-y divide-slate-200/70">{filtered.map((employee) => <tr key={employee.employeeId} className="transition hover:bg-slate-50"><td className="px-5 py-3 font-semibold text-slate-800"><Link className="hover:text-blue-700" href={`/hr/employees/${employee.employeeId}`}>{employee.name}</Link><span className="mt-0.5 block text-xs font-normal text-slate-500">{employee.employeeId}</span>{employee.promotionHistory?.length ? <span className="mt-1 block text-xs font-normal text-slate-500">{employee.promotionHistory.length} promotion record(s)</span> : null}</td><td className="px-5 py-3 text-slate-600">{employee.email}</td><td className="px-5 py-3"><span className="rounded-full bg-blue-50 px-2.5 py-1 text-xs font-semibold text-[#3B82F6]">{employee.role}</span></td><td className="px-5 py-3 text-slate-600">{normalizeDepartment(employee.department) || "—"}</td><td className="px-5 py-3 text-slate-600">{employee.designation || "—"}</td><td className="px-5 py-3"><span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${employee.active ? "bg-green-50 text-green-700" : "bg-slate-100 text-slate-600"}`}>{employee.active ? "Active" : "Inactive"}</span></td><td className="px-5 py-3"><div className="flex flex-wrap items-center gap-2">{employee.role === "EMPLOYEE" && employee.active && <Link href={`/hr/employees/${employee.employeeId}/promote`} className="rounded-lg border border-blue-200 px-3 py-1.5 text-xs font-semibold text-blue-700">Promote</Link>}{(allowAdminRole || employee.role !== "ADMIN") && <><Link href={`/hr/employees/${employee.employeeId}/edit`} className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold">Edit</Link><button onClick={() => remove(employee)} className="rounded-lg border border-red-200 px-3 py-1.5 text-xs font-semibold text-red-700 hover:bg-red-50">Delete</button></>}</div></td></tr>)}</tbody>
    </table></div> : <div className="mt-4 rounded-2xl border border-dashed border-slate-300 bg-white/40 p-8 text-center text-sm text-slate-500">No employees match these filters.</div>}
    {error && <p role="alert" className="mt-3 text-sm text-red-700">{error}</p>}
    <p className="mt-2 text-xs text-slate-500">Showing {filtered.length} of {employees.length} employees.</p>
  </>;
}
