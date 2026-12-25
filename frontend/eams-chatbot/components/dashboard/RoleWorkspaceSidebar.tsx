"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import SidebarLink from "./SidebarLink";
import SidebarHeader, { type SidebarCollapseProps } from "./SidebarHeader";
import { MANAGER_SECTIONS, useManagerNavigation } from "./ManagerNavigationContext";

type WorkspaceRole = "HR" | "MANAGER";

const SELF_LINKS = [
  { href: "/employee", label: "My overview", icon: "dashboard" },
  { href: "/employee/my-attendance", label: "My attendance", icon: "attendance" },
  { href: "/employee/my-leaves", label: "My leaves", icon: "leave" },
  { href: "/employee/my-salary", label: "My salary", icon: "reports" },
];

const ROLE_CONFIG = {
  HR: {
    label: "HR workspace",
    roleHome: "/hr",
    roleLinks: [
      { href: "/hr", label: "Overview", icon: "dashboard" },
      { href: "/hr/employees", label: "Employees", icon: "users" },
      { href: "/hr/leaves", label: "Leave approvals", icon: "leave" },
      { href: "/hr/work-from-home", label: "WFH requests", icon: "home" },
      { href: "/hr/attendance", label: "Attendance & reports", icon: "attendance" },
      { href: "/hr/compensation", label: "Comp-off & overtime", icon: "reports" },
      { href: "/hr/salary", label: "Payroll", icon: "reports" },
    ],
  },
  MANAGER: {
    label: "Manager workspace",
    roleHome: "/manager",
    roleLinks: [
      { href: "/manager", label: "Overview", icon: "dashboard" },
      { href: "/manager/team-attendance", label: "Team attendance", icon: "attendance" },
      { href: "/manager/team-leaves", label: "Team leave approvals", icon: "leave" },
    ],
  },
} as const;

const HR_GROUPS = [
  { title: "People", links: [{ href: "/hr/employees", label: "Employee management", icon: "users" }] },
  { title: "Announcements", links: [{ href: "/hr/announcements", label: "Announcement list", icon: "reports" }] },
  { title: "Policies Configuration", links: [
    { href: "/hr/policies/attendance", label: "Attendance policy", icon: "attendance" }, { href: "/hr/policies/leave", label: "Leave policy", icon: "leave" },
    { href: "/hr/policies/wfh", label: "WFH policy", icon: "home" }, { href: "/hr/policies/overtime", label: "Overtime policy", icon: "reports" }, { href: "/hr/policies/working-hours", label: "Working hours", icon: "reports" },
  ] },
  { title: "Holiday Calendar", links: [{ href: "/hr/holidays", label: "Calendar", icon: "holiday" }] },
  { title: "Leave Management", links: [{ href: "/hr/leaves", label: "Leave requests", icon: "leave" }, { href: "/hr/modules/leave-config", label: "Leave configuration", icon: "reports" }, { href: "/hr/modules/leave-balances", label: "Employee balances", icon: "users" }, { href: "/hr/modules/leave-history", label: "Leave history", icon: "reports" }] },
  { title: "WFH Management", links: [{ href: "/hr/work-from-home", label: "WFH requests", icon: "home" }, { href: "/hr/modules/wfh-config", label: "WFH configuration", icon: "reports" }, { href: "/hr/modules/wfh-history", label: "WFH history", icon: "reports" }] },
  { title: "Comp-Off Management", links: [{ href: "/hr/compensation", label: "Comp-off requests", icon: "reports" }, { href: "/hr/modules/compoff-config", label: "Comp-off configuration", icon: "reports" }, { href: "/hr/modules/compoff-balances", label: "Comp-off balances", icon: "users" }] },
  { title: "Overtime Management", links: [{ href: "/hr/modules/overtime-requests", label: "Overtime requests", icon: "reports" }, { href: "/hr/modules/overtime-config", label: "Overtime configuration", icon: "reports" }, { href: "/hr/modules/overtime-reports", label: "Overtime reports", icon: "reports" }] },
  { title: "Daily Activities", links: [{ href: "/hr/modules/activities", label: "Employee activities", icon: "attendance" }, { href: "/hr/modules/activity-reports", label: "Activity reports", icon: "reports" }] },
  { title: "Timesheet Management", links: [{ href: "/hr/modules/timesheets", label: "Manager timesheets", icon: "reports" }, { href: "/hr/modules/timesheets/bulk-download", label: "Bulk download", icon: "reports" }] },
  { title: "Performance Management", links: [{ href: "/hr/modules/employee-performance", label: "Employee performance", icon: "reports" }, { href: "/hr/modules/department-performance", label: "Department performance", icon: "users" }, { href: "/hr/modules/performance-reports", label: "Performance reports", icon: "reports" }] },
  { title: "Document Management", links: [{ href: "/hr/modules/document-templates", label: "Document templates", icon: "reports" }, { href: "/hr/modules/documents/new", label: "Generate document", icon: "reports" }, { href: "/hr/modules/documents", label: "Generated history", icon: "reports" }] },
  { title: "Job Portal", links: [{ href: "/hr/modules/jobs", label: "Job listings", icon: "users" }, { href: "/hr/modules/applicants", label: "Applicants", icon: "users" }, { href: "/hr/modules/recruitment-reports", label: "Recruitment reports", icon: "reports" }] },
  { title: "Other", links: [{ href: "/hr/attendance", label: "Attendance", icon: "attendance" }, { href: "/hr/salary", label: "Payroll", icon: "reports" }] },
];

export default function RoleWorkspaceSidebar({
  role,
  collapsed,
  onToggle,
  onClose,
  onNavigate,
}: {
  role: WorkspaceRole;
  onNavigate?: () => void;
} & SidebarCollapseProps) {
  const pathname = usePathname();
  const managerNavigation = useManagerNavigation();
  const isSelfWorkspace = pathname.startsWith("/employee");
  const isManagerWorkspace = role === "MANAGER" && !isSelfWorkspace;
  const config = ROLE_CONFIG[role];
  const destination = isSelfWorkspace ? config.roleHome : "/employee";
  const links = isSelfWorkspace ? SELF_LINKS : config.roleLinks;

  return (
    <nav className={`flex h-full flex-col justify-between overflow-y-auto ${collapsed ? "p-3" : "p-4"}`}>
      <div className="space-y-1">
        <SidebarHeader collapsed={collapsed} onToggle={onToggle} onClose={onClose} workspaceLabel={isSelfWorkspace ? "My workspace" : config.label} />
        <Link
          href={destination}
          onClick={onNavigate}
          aria-label={isSelfWorkspace ? "Switch to role workspace" : "Switch to my workspace"}
          title={collapsed ? (isSelfWorkspace ? "Switch to role workspace" : "Switch to my workspace") : undefined}
          className={`mb-6 flex items-center rounded-xl border border-white/15 bg-white/5 py-3 text-left transition hover:bg-white/10 ${
            collapsed ? "justify-center px-2" : "justify-between px-3"
          }`}
        >
          {collapsed ? (
            <span aria-hidden="true" className="text-sm font-bold text-white">↔</span>
          ) : <span>
            <span className="block text-[10px] font-bold uppercase tracking-[0.14em] text-slate-300">Viewing</span>
            <span className="mt-0.5 block text-sm font-bold text-white">{isSelfWorkspace ? "My workspace" : config.label}</span>
          </span>}
          {!collapsed && <span className="rounded-lg bg-white/15 px-2 py-1 text-xs font-semibold text-white">Switch</span>}
        </Link>

        {isManagerWorkspace ? (
          <>
            {MANAGER_SECTIONS.map((link) => (
              <SidebarLink
                key={link.name}
                href="/manager"
                label={link.name}
                icon={link.icon}
                collapsed={collapsed}
                active={pathname === "/manager" && managerNavigation.section === link.name}
                onNavigate={() => {
                  managerNavigation.setSection(link.name);
                  onNavigate?.();
                }}
              />
            ))}
            <SidebarLink href="/manager/team-attendance" label="Team attendance" icon="attendance" collapsed={collapsed} onNavigate={onNavigate} />
            <SidebarLink href="/manager/team-leaves" label="Team leave approvals" icon="leave" collapsed={collapsed} onNavigate={onNavigate} />
          </>
        ) : role === "HR" && !isSelfWorkspace ? (
          <>
            <SidebarLink href="/hr" label="Overview" icon="dashboard" collapsed={collapsed} onNavigate={onNavigate} />
            {HR_GROUPS.map((group) => group.links.length === 1 ? (
              <SidebarLink key={group.title} {...group.links[0]} collapsed={collapsed} onNavigate={onNavigate} />
            ) : (
              <details key={group.title} open={group.links.some((link) => pathname === link.href || pathname.startsWith(`${link.href}/`))} className="group rounded-xl">
                <summary className={`flex min-h-11 cursor-pointer list-none items-center justify-between rounded-xl px-3 text-xs font-bold uppercase tracking-wider text-slate-300 hover:bg-white/10 ${collapsed ? "sr-only" : ""}`}>{group.title}<span aria-hidden="true">⌄</span></summary>
                <div className="space-y-1 pl-2">{group.links.map((link) => <SidebarLink key={link.href} {...link} collapsed={collapsed} onNavigate={onNavigate} />)}</div>
              </details>
            ))}
          </>
        ) : (
          links.map((link) => <SidebarLink key={link.href} {...link} collapsed={collapsed} onNavigate={onNavigate} />)
        )}
      </div>
    </nav>
  );
}
