"use client";

import { useState, type FormEvent } from "react";
import { updateEmployee } from "@/lib/api/employees";
import { DEPARTMENTS } from "@/lib/constants/departments";
import type { EditEmployeeDto } from "@/types/chat";
import type { EmployeeResponse } from "@/types/employee";
import type { Role } from "@/types/user";

const ALL_DEPARTMENTS = Array.from(
  new Set([
    ...DEPARTMENTS,
    "Information Technology",
    "Finance & Accounts",
    "Marketing & Sales",
  ])
);

export default function EditEmployeeChatCard({
  employee,
  onUpdated,
}: {
  employee: EditEmployeeDto;
  onUpdated: (updated: EmployeeResponse) => void;
}) {
  const [name, setName] = useState(employee.name ?? "");
  const [email, setEmail] = useState(employee.email ?? "");
  const [role, setRole] = useState<Role>((employee.role as Role) || "EMPLOYEE");
  const [department, setDepartment] = useState(employee.department ?? "");
  const [designation, setDesignation] = useState(employee.designation ?? "");
  const [managerId, setManagerId] = useState(employee.managerId ?? "");
  const [dateOfJoining, setDateOfJoining] = useState(employee.dateOfJoining ?? "");
  const [contactNumber, setContactNumber] = useState(employee.contactNumber ?? "");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState<EmployeeResponse | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting) return;
    setError(null);
    setSubmitting(true);
    try {
      const updated = await updateEmployee(employee.employeeId, {
        name: name.trim(),
        email: email.trim(),
        role,
        department: department.trim(),
        designation: designation.trim(),
        managerId: managerId.trim() || undefined,
        dateOfJoining: dateOfJoining || undefined,
        contactNumber: contactNumber.trim() || undefined,
      });
      setSaved(updated);
      onUpdated(updated);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to update employee.");
    } finally {
      setSubmitting(false);
    }
  }

  if (saved) {
    return (
      <div className="mt-2.5 rounded-xl border border-green-200 bg-green-50 p-3.5 text-xs text-green-900">
        <p className="font-bold">Employee updated successfully!</p>
        <dl className="mt-2 space-y-1">
          <div className="flex justify-between gap-2">
            <dt className="text-green-700">Name</dt>
            <dd className="font-semibold">{saved.name}</dd>
          </div>
          <div className="flex justify-between gap-2">
            <dt className="text-green-700">Department</dt>
            <dd className="font-semibold">{saved.department}</dd>
          </div>
          <div className="flex justify-between gap-2">
            <dt className="text-green-700">Designation</dt>
            <dd className="font-semibold">{saved.designation}</dd>
          </div>
          <div className="flex justify-between gap-2">
            <dt className="text-green-700">Role</dt>
            <dd className="font-semibold">{saved.role}</dd>
          </div>
        </dl>
      </div>
    );
  }

  const inputCls =
    "w-full rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-800 placeholder:text-slate-400 focus:border-blue-500 focus:outline-none";

  return (
    <form
      onSubmit={handleSubmit}
      className="mt-2.5 space-y-2.5 rounded-xl border border-blue-200 bg-white p-3.5 text-xs text-[#1F2937] shadow-sm"
    >
      <p className="font-bold uppercase tracking-wide text-[#24445F]">
        Edit Employee · {employee.name}
      </p>

      {error && (
        <div
          role="alert"
          className="rounded-lg border border-red-200 bg-red-50 px-2.5 py-1.5 text-red-700"
        >
          {error}
        </div>
      )}

      <div className="grid gap-2 sm:grid-cols-2">
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Full Name *</span>
          <input required value={name} onChange={(e) => setName(e.target.value)} className={inputCls} />
        </label>
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Email *</span>
          <input required type="email" value={email} onChange={(e) => setEmail(e.target.value)} className={inputCls} />
        </label>
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Role *</span>
          <select value={role} onChange={(e) => setRole(e.target.value as Role)} className={inputCls}>
            <option value="EMPLOYEE">Employee</option>
            <option value="MANAGER">Manager</option>
            <option value="HR">HR</option>
            <option value="ADMIN">Admin</option>
          </select>
        </label>
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Department *</span>
          <input
            required
            list={`dept-options-${employee.employeeId}`}
            value={department}
            onChange={(e) => setDepartment(e.target.value)}
            className={inputCls}
          />
          <datalist id={`dept-options-${employee.employeeId}`}>
            {ALL_DEPARTMENTS.map((dept) => (
              <option key={dept} value={dept} />
            ))}
          </datalist>
        </label>
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Designation *</span>
          <input required value={designation} onChange={(e) => setDesignation(e.target.value)} className={inputCls} />
        </label>
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Manager ID (optional)</span>
          <input value={managerId} onChange={(e) => setManagerId(e.target.value)} className={inputCls} />
        </label>
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Date of Joining</span>
          <input type="date" value={dateOfJoining} onChange={(e) => setDateOfJoining(e.target.value)} className={inputCls} />
        </label>
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Contact Number</span>
          <input value={contactNumber} onChange={(e) => setContactNumber(e.target.value)} className={inputCls} />
        </label>
      </div>

      <button
        type="submit"
        disabled={submitting}
        className="w-full rounded-lg bg-[#3B82F6] px-3 py-2 text-xs font-semibold text-white transition hover:bg-[#24445F] disabled:opacity-50"
      >
        {submitting ? "Saving changes…" : "Save Changes"}
      </button>
    </form>
  );
}
