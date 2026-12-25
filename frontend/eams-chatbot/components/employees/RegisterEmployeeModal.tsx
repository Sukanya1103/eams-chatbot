"use client";

import { useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import { registerEmployee, updateEmployee } from "@/lib/api/employees";
import type { EmployeeResponse, EmployeeSummary, RegisterEmployeeRequest } from "@/types/employee";
import type { Role } from "@/types/user";
import { DEPARTMENTS } from "@/lib/constants/departments";

const roles: Role[] = ["EMPLOYEE", "MANAGER", "HR", "ADMIN"];
const emptyForm: RegisterEmployeeRequest = {
  name: "", email: "", role: "EMPLOYEE", designation: "", department: "",
};

export default function RegisterEmployeeModal({
  employee,
  managers = [],
  allowAdminRole = true,
  openOnMount = false,
}: {
  employee?: EmployeeSummary;
  managers?: EmployeeSummary[];
  allowAdminRole?: boolean;
  openOnMount?: boolean;
}) {
  const router = useRouter();
  const [open, setOpen] = useState(openOnMount);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<EmployeeResponse | null>(null);
  const [form, setForm] = useState<RegisterEmployeeRequest>(() => employee ? {
    name: employee.name, email: employee.email, role: employee.role, designation: employee.designation,
    department: employee.department, managerId: employee.managerId ?? "", dateOfJoining: employee.dateOfJoining ?? "", contactNumber: employee.contactNumber ?? "",
  } : emptyForm);

  function close() { setOpen(false); setError(null); setResult(null); }
  function openForm() {
    setForm(employee ? {
      name: employee.name,
      email: employee.email,
      role: employee.role,
      designation: employee.designation,
      department: employee.department,
      managerId: employee.managerId ?? "",
      dateOfJoining: employee.dateOfJoining ?? "",
      contactNumber: employee.contactNumber ?? "",
    } : emptyForm);
    setResult(null);
    setError(null);
    setOpen(true);
  }
  function update(field: keyof RegisterEmployeeRequest, value: string) {
    setForm((current) => ({ ...current, [field]: value }));
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setIsSubmitting(true);
    try {
      const payload = {
        ...form,
        managerId: form.managerId || undefined,
        dateOfJoining: form.dateOfJoining || undefined,
        contactNumber: form.contactNumber || undefined,
      };
      setResult(employee
        ? await updateEmployee(employee.employeeId, payload)
        : await registerEmployee(payload));
      router.refresh();
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Employee could not be saved.");
    } finally {
      setIsSubmitting(false);
    }
  }

  return <>
    {!openOnMount && <button onClick={openForm} className={employee
      ? "rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-[#24445F] hover:bg-slate-50"
      : "rounded-lg bg-[#3B82F6] px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-[#24445F] focus:outline-none focus:ring-4 focus:ring-blue-100"}>
      {employee ? "Edit" : "Register employee"}
    </button>}
    {open && <div className="fixed inset-0 z-50 grid place-items-center bg-slate-950/45 p-4" role="dialog" aria-modal="true" aria-label={employee ? "Edit employee" : "Register employee"}>
      <div className="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-2xl bg-white shadow-2xl">
        <header className="flex items-start justify-between border-b border-slate-200 px-6 py-5">
          <div>
            <p className="text-xs font-bold uppercase tracking-[0.16em] text-[#3B82F6]">People operations</p>
            <h2 className="mt-1 text-xl font-bold text-slate-950">{employee ? "Update employee" : "Register new employee"}</h2>
            <p className="mt-1 text-sm text-slate-500">{employee ? "Update the employee profile and account role." : "Create a secure workspace account and issue a temporary password."}</p>
          </div>
          <button onClick={close} aria-label="Close employee form" className="rounded-lg px-3 py-1 text-xl text-slate-500 hover:bg-blue-50 hover:text-[#24445F]">×</button>
        </header>
        {result ? <div className="p-6">
          {result.temporaryPassword ? <div className="rounded-xl border border-blue-200 bg-blue-50 p-5">
            <p className="font-semibold text-slate-950">{result.name} is ready to sign in.</p>
            <dl className="mt-4 grid gap-3 text-sm sm:grid-cols-2">
              <Credential label="Work email" value={result.email} />
              <Credential label="Temporary password" value={result.temporaryPassword} />
            </dl>
          </div> : <p role="status" className="rounded-xl border border-green-200 bg-green-50 p-5 text-sm font-semibold text-green-800">Employee details updated.</p>}
          <button onClick={close} className="mt-5 rounded-lg bg-[#3B82F6] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#24445F]">Done</button>
        </div> : <form onSubmit={submit} className="p-6">
          <div className="grid gap-4 sm:grid-cols-2">
            <FormInput label="Full name" value={form.name} onChange={(value) => update("name", value)} required />
            <FormInput label="Work email" type="email" value={form.email} onChange={(value) => update("email", value)} required />
            <FormInput label="Designation" value={form.designation} onChange={(value) => update("designation", value)} required />
            <div><label htmlFor="employee-department" className="text-sm font-medium text-slate-700">Department</label><select id="employee-department" required value={form.department} onChange={(event) => update("department", event.target.value)} className={inputClass}><option value="" disabled>Select a department</option>{[...new Set([...DEPARTMENTS, form.department].filter(Boolean))].map((department) => <option key={department} value={department}>{department}</option>)}</select></div>
            <div><label htmlFor="employee-role" className="text-sm font-medium text-slate-700">Role</label><select id="employee-role" value={form.role} onChange={(event) => update("role", event.target.value)} className={inputClass}>{roles.filter((role) => allowAdminRole || role !== "ADMIN").map((role) => <option key={role} value={role}>{role}</option>)}</select></div>
            <div><label htmlFor="employee-manager" className="text-sm font-medium text-slate-700">Reports to</label><select id="employee-manager" value={form.managerId ?? ""} onChange={(event) => update("managerId", event.target.value)} className={inputClass}><option value="">No manager</option>{managers.filter((manager) => manager.employeeId !== employee?.employeeId && manager.active && (manager.role === "MANAGER" || manager.role === "ADMIN")).map((manager) => <option key={manager.employeeId} value={manager.employeeId}>{manager.name} · {manager.department}</option>)}</select></div>
            <FormInput label="Date of joining" type="date" value={form.dateOfJoining ?? ""} onChange={(value) => update("dateOfJoining", value)} />
            <FormInput label="Contact number" value={form.contactNumber ?? ""} onChange={(value) => update("contactNumber", value)} placeholder="Optional" />
          </div>
          {error && <p role="alert" className="mt-4 text-sm text-red-600">{error}</p>}
          <footer className="mt-6 flex justify-end gap-3 border-t border-slate-200 pt-5">
            <button type="button" onClick={close} className="rounded-lg px-4 py-2.5 text-sm font-semibold text-slate-600 hover:bg-blue-50">Cancel</button>
            <button disabled={isSubmitting} className="rounded-lg bg-[#3B82F6] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#24445F] disabled:opacity-50">{isSubmitting ? "Saving..." : employee ? "Save changes" : "Create employee"}</button>
          </footer>
        </form>}
      </div>
    </div>}
  </>;
}

function FormInput({ label, value, onChange, type = "text", required = false, placeholder }: { label: string; value: string; onChange: (value: string) => void; type?: string; required?: boolean; placeholder?: string }) {
  return <div><label className="text-sm font-medium text-slate-700">{label}</label><input required={required} type={type} value={value} placeholder={placeholder} onChange={(event) => onChange(event.target.value)} className={inputClass} /></div>;
}

function Credential({ label, value }: { label: string; value?: string }) {
  return <div><dt className="text-xs font-semibold uppercase tracking-wide text-[#24445F]">{label}</dt><dd className="mt-1 break-all font-mono text-slate-950">{value}</dd></div>;
}

const inputClass = "mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2.5 text-sm text-slate-950 outline-none focus:border-[#3B82F6] focus:ring-2 focus:ring-blue-100";
