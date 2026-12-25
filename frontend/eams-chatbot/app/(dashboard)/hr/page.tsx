import Link from "next/link";
import { getCurrentUser } from "@/lib/auth/getCurrentUser";
import { getHrDashboard } from "@/lib/server/hrDashboard";

export default async function HrOverviewPage() {
  const [user, data] = await Promise.all([getCurrentUser(), getHrDashboard()]);

  if (!data) {
    return <section className="rounded-2xl border border-amber-200 bg-amber-50 p-6 text-amber-950">
      <h1 className="text-xl font-bold">HR dashboard is unavailable</h1>
      <p className="mt-2 text-sm">The workforce summary could not be loaded. Check the backend connection and try again.</p>
    </section>;
  }

  const metrics = [
    { label: "Total employees", value: data.totalEmployees, hint: "All employee profiles", href: "/hr/employees", tone: "blue" },
    { label: "Active employees", value: data.activeEmployees, hint: "Accounts enabled", href: "/hr/employees", tone: "green" },
    { label: "Present today", value: data.employeesPresentToday, hint: "Attendance recorded", href: "/hr/attendance", tone: "blue" },
    { label: "Absent today", value: data.employeesAbsentToday, hint: "Not present or on leave", href: "/hr/attendance", tone: "rose" },
    { label: "On leave", value: data.employeesOnLeave, hint: "Approved leave today", href: "/hr/leaves", tone: "amber" },
    { label: "Working remotely", value: data.employeesWorkingFromHome, hint: "Approved WFH today", href: "/hr/work-from-home", tone: "violet" },
  ];
  const queue = [
    { label: "Leave requests", value: data.pendingLeaveRequests, href: "/hr/leaves", tone: "bg-amber-100 text-amber-800" },
    { label: "Comp-off requests", value: data.pendingCompOffRequests, href: "/hr/compensation", tone: "bg-blue-100 text-blue-800" },
    { label: "WFH requests", value: data.pendingWorkFromHomeRequests, href: "/hr/work-from-home", tone: "bg-violet-100 text-violet-800" },
  ];
  const maxDepartment = Math.max(1, ...data.departments.map((item) => item.employees));

  return <div className="mx-auto max-w-7xl space-y-6">
    <header className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
      <div className="flex flex-col justify-between gap-5 bg-gradient-to-r from-[#15354B] via-[#24445F] to-[#32617D] px-6 py-7 text-white sm:flex-row sm:items-center sm:px-8">
        <div><p className="text-xs font-bold uppercase tracking-[0.2em] text-sky-200">People operations</p><h1 className="mt-2 text-2xl font-black tracking-tight sm:text-3xl">Good day, {user?.name ?? "HR team"}</h1><p className="mt-2 max-w-xl text-sm text-blue-100">Your organization at a glance. Review today’s workforce and keep people operations moving.</p></div>
      </div>
      <div className="grid grid-cols-1 divide-y divide-slate-100 sm:grid-cols-3 sm:divide-x sm:divide-y-0">
        {queue.map((item) => <Link key={item.label} href={item.href} className="flex items-center justify-between px-6 py-4 transition hover:bg-slate-50 sm:px-8"><span className="text-sm font-semibold text-slate-700">{item.label} awaiting review</span><span className={`rounded-full px-3 py-1 text-sm font-black ${item.tone}`}>{item.value}</span></Link>)}
      </div>
    </header>

    <section aria-label="Workforce overview" className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
      {metrics.map((metric) => <Link key={metric.label} href={metric.href} className="group rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:-translate-y-0.5 hover:shadow-md">
        <div className="flex items-start justify-between"><p className="text-sm font-semibold text-slate-600">{metric.label}</p><span className={`h-2.5 w-2.5 rounded-full ${metric.tone === "green" ? "bg-emerald-500" : metric.tone === "rose" ? "bg-rose-500" : metric.tone === "amber" ? "bg-amber-500" : metric.tone === "violet" ? "bg-violet-500" : "bg-sky-500"}`} /></div>
        <p className="mt-4 text-3xl font-black tracking-tight text-[#24445F]">{metric.value}</p><p className="mt-1 text-xs text-slate-500">{metric.hint}</p>
      </Link>)}
    </section>

    <section className="grid gap-6 lg:grid-cols-[1.2fr_0.8fr]">
      <article className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex items-start justify-between gap-4"><div><p className="text-xs font-bold uppercase tracking-[0.16em] text-sky-700">Organization</p><h2 className="mt-1 text-lg font-bold text-slate-900">Department distribution</h2></div><Link href="/hr/employees" className="text-sm font-semibold text-sky-700 hover:text-sky-900">View directory →</Link></div>
        {data.departments.length ? <div className="mt-5 space-y-4">{data.departments.slice(0, 7).map((item) => <div key={item.department}><div className="mb-1.5 flex justify-between gap-3 text-sm"><span className="truncate font-medium text-slate-700">{item.department}</span><span className="font-bold text-slate-900">{item.employees}</span></div><div className="h-2 overflow-hidden rounded-full bg-slate-100"><div className="h-full rounded-full bg-gradient-to-r from-sky-600 to-cyan-400" style={{ width: `${Math.max(5, (item.employees / maxDepartment) * 100)}%` }} /></div></div>)}</div> : <p className="mt-5 rounded-xl bg-slate-50 px-4 py-8 text-center text-sm text-slate-500">Department details will appear as employee profiles are assigned.</p>}
      </article>
      <article className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <p className="text-xs font-bold uppercase tracking-[0.16em] text-sky-700">HR workspace</p><h2 className="mt-1 text-lg font-bold text-slate-900">Quick access</h2>
        <div className="mt-4 grid gap-2">{[
          ["Employee directory", "Manage profiles, roles, and reporting lines", "/hr/employees"],
          ["Attendance", "Review organization attendance records", "/hr/attendance"],
          ["Leave management", "Review requests and employee leave history", "/hr/leaves"],
          ["Work from home", "Review remote work requests", "/hr/work-from-home"],
          ["Comp-off", "Review compensation day requests", "/hr/compensation"],
          ["Salary", "Manage salary records and generation", "/hr/salary"],
        ].map(([title, copy, href]) => <Link key={href} href={href} className="group flex items-center justify-between rounded-xl border border-slate-100 px-4 py-3 transition hover:border-sky-200 hover:bg-sky-50"><div><p className="text-sm font-bold text-slate-800">{title}</p><p className="mt-0.5 text-xs text-slate-500">{copy}</p></div><span aria-hidden="true" className="ml-3 text-slate-400 transition group-hover:translate-x-0.5 group-hover:text-sky-700">→</span></Link>)}</div>
      </article>
    </section>
  </div>;
}
