import EmployeeDirectory from "@/components/employees/EmployeeDirectory";
import Link from "next/link";
import { getEmployees } from "@/lib/server/employees";

export default async function HrEmployeesPage() {
  const employees = await getEmployees();
  const active = employees.filter((employee) => employee.active).length;

  return <div>
    <header className="flex flex-col gap-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-lg sm:flex-row sm:items-center sm:justify-between">
      <div><p className="text-xs font-bold uppercase tracking-[0.16em] text-[#3B82F6]">People operations</p><h1 className="mt-2 text-2xl font-bold text-[#1F2937]">Employee management</h1><p className="mt-1 text-sm text-[#64748B]">{active} active · {employees.length} total employees</p></div>
      <Link href="/hr/employees/new" className="rounded-xl bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white">Add employee</Link>
    </header>
    <EmployeeDirectory employees={employees} allowAdminRole={false} />
  </div>;
}
