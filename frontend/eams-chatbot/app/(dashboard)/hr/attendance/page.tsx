import EmployeeActivityReports from "@/components/attendance/EmployeeActivityReports";
import { getAttendance } from "@/lib/server/attendance";

export default async function HrAttendancePage() {
  const records = await getAttendance();
  return <div>
    <header className="rounded-2xl border border-slate-200 bg-white p-6 shadow-lg">
      <p className="text-xs font-bold uppercase tracking-[0.16em] text-[#3B82F6]">People operations</p>
      <h1 className="mt-2 text-2xl font-bold text-[#1F2937]">Attendance and performance</h1>
      <p className="mt-1 text-sm text-[#64748B]">Review employee activity and download backend-recorded timesheets.</p>
    </header>
    <EmployeeActivityReports records={records} />
  </div>;
}
