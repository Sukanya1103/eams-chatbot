"use client";

import { useState, type FormEvent } from "react";
import { registerEmployee } from "@/lib/api/employees";
import { DEPARTMENTS } from "@/lib/constants/departments";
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

export default function RegisterEmployeeChatCard({
  onRegistered,
}: {
  onRegistered: (employee: EmployeeResponse) => void;
}) {
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [role, setRole] = useState<Role>("EMPLOYEE");
  const [department, setDepartment] = useState<string>(ALL_DEPARTMENTS[0]);
  const [designation, setDesignation] = useState("");
  const [managerId, setManagerId] = useState("");
  const [dateOfJoining, setDateOfJoining] = useState("");
  const [contactNumber, setContactNumber] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [created, setCreated] = useState<EmployeeResponse | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting) return;
    setError(null);
    setSubmitting(true);
    try {
      const result = await registerEmployee({
        name: name.trim(),
        email: email.trim(),
        role,
        department,
        designation: designation.trim(),
        managerId: managerId.trim() || undefined,
        dateOfJoining: dateOfJoining || undefined,
        contactNumber: contactNumber.trim() || undefined,
      });
      setCreated(result);
      onRegistered(result);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to register employee.");
    } finally {
      setSubmitting(false);
    }
  }

  if (created) {
    return (
      <div className="mt-2.5 rounded-xl border border-green-200 bg-green-50 p-3.5 text-xs text-green-900">
        <p className="font-bold">Employee registered successfully!</p>
        <dl className="mt-2 space-y-1">
          <div className="flex justify-between gap-2">
            <dt className="text-green-700">Name</dt>
            <dd className="font-semibold">{created.name}</dd>
          </div>
          <div className="flex justify-between gap-2">
            <dt className="text-green-700">Email</dt>
            <dd className="font-semibold">{created.email}</dd>
          </div>
          <div className="flex justify-between gap-2">
            <dt className="text-green-700">Role</dt>
            <dd className="font-semibold">{created.role}</dd>
          </div>
          <div className="flex justify-between gap-2">
            <dt className="text-green-700">Department</dt>
            <dd className="font-semibold">{created.department}</dd>
          </div>
          <div className="flex justify-between gap-2">
            <dt className="text-green-700">Employee ID</dt>
            <dd className="font-mono font-semibold">{created.employeeId}</dd>
          </div>
          {created.temporaryPassword && (
            <div className="mt-2 rounded-lg border border-green-300 bg-white px-2.5 py-2">
              <p className="text-[11px] font-medium text-green-800">
                Temporary password (share securely — shown once):
              </p>
              <p className="mt-0.5 select-all font-mono text-sm font-bold text-slate-900">
                {created.temporaryPassword}
              </p>
            </div>
          )}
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
        Register New Employee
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
          <input
            required
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="e.g. Rohan Mehta"
            className={inputCls}
          />
        </label>
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Email *</span>
          <input
            required
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="rohan@company.com"
            className={inputCls}
          />
        </label>
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Role *</span>
          <select
            value={role}
            onChange={(e) => setRole(e.target.value as Role)}
            className={inputCls}
          >
            <option value="EMPLOYEE">Employee</option>
            <option value="MANAGER">Manager</option>
            <option value="HR">HR</option>
            <option value="ADMIN">Admin</option>
          </select>
        </label>
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Department *</span>
          <select
            value={department}
            onChange={(e) => setDepartment(e.target.value)}
            className={inputCls}
          >
            {ALL_DEPARTMENTS.map((dept) => (
              <option key={dept} value={dept}>
                {dept}
              </option>
            ))}
          </select>
        </label>
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Designation *</span>
          <input
            required
            value={designation}
            onChange={(e) => setDesignation(e.target.value)}
            placeholder="e.g. Software Developer"
            className={inputCls}
          />
        </label>
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Manager ID (optional)</span>
          <input
            value={managerId}
            onChange={(e) => setManagerId(e.target.value)}
            placeholder="Leave blank if none"
            className={inputCls}
          />
        </label>
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Date of Joining</span>
          <input
            type="date"
            value={dateOfJoining}
            onChange={(e) => setDateOfJoining(e.target.value)}
            className={inputCls}
          />
        </label>
        <label className="space-y-1">
          <span className="font-medium text-slate-600">Contact Number</span>
          <input
            value={contactNumber}
            onChange={(e) => setContactNumber(e.target.value)}
            placeholder="+91-98..."
            className={inputCls}
          />
        </label>
      </div>

      <button
        type="submit"
        disabled={submitting}
        className="w-full rounded-lg bg-[#3B82F6] px-3 py-2 text-xs font-semibold text-white transition hover:bg-[#24445F] disabled:opacity-50"
      >
        {submitting ? "Registering employee…" : "Register Employee"}
      </button>
    </form>
  );
}
