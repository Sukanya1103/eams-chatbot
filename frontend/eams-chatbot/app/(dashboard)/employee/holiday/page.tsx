import EmployeeFeaturePage from "../EmployeeFeaturePage";
import { getPublishedHolidays } from "@/lib/server/hrRecords";

const dateFormatter = new Intl.DateTimeFormat("en-IN", { day: "numeric", month: "long", year: "numeric", timeZone: "UTC" });
const weekdayFormatter = new Intl.DateTimeFormat("en-IN", { weekday: "long", timeZone: "UTC" });

export default async function EmployeeHolidaysPage() {
  const holidays = await getPublishedHolidays();
  return <EmployeeFeaturePage title="Holiday Calendar" description="Published holidays for your organization." emptyTitle="No holidays" emptyDescription="HR has not published any holidays yet.">
    {holidays.length ? <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white"><table className="w-full min-w-[650px] text-left text-sm"><thead className="bg-[#F4F7FA] text-xs font-semibold uppercase tracking-wide text-slate-600"><tr><th className="px-4 py-3">Holiday</th><th className="px-4 py-3">Date</th><th className="px-4 py-3">Weekday</th><th className="px-4 py-3">Type</th><th className="px-4 py-3">Departments</th></tr></thead><tbody className="divide-y divide-slate-200 text-slate-700">{holidays.filter((record) => typeof record.data.date === "string").sort((a, b) => String(a.data.date).localeCompare(String(b.data.date))).map((record) => { const date = new Date(`${String(record.data.date)}T00:00:00Z`); return <tr key={record.id} className="hover:bg-slate-50"><th scope="row" className="px-4 py-3 font-medium">{String(record.data.title)}</th><td className="px-4 py-3">{dateFormatter.format(date)}</td><td className="px-4 py-3">{weekdayFormatter.format(date)}</td><td className="px-4 py-3">{String(record.data.type ?? "Organizational")}</td><td className="px-4 py-3">{Array.isArray(record.data.departments) && record.data.departments.length ? record.data.departments.join(", ") : "All employees"}</td></tr>; })}</tbody></table></div> : <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-600">No company holidays have been published yet.</div>}
  </EmployeeFeaturePage>;
}
