"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import SidebarHeader, { type SidebarCollapseProps } from "./SidebarHeader";
import SidebarIcon, { type SidebarIconName } from "./SidebarIcon";

const ITEMS: { label: string; href: string; icon: SidebarIconName }[] = [
  { label: "Dashboard", href: "/employee", icon: "dashboard" },
  { label: "Attendance", href: "/employee/my-attendance", icon: "attendance" },
  { label: "Leave", href: "/employee/my-leaves", icon: "leave" },
  { label: "Holiday", href: "/employee/holiday", icon: "holiday" },
  { label: "Overtime", href: "/employee/overtime", icon: "overtime" },
  { label: "Work From Home", href: "/employee/work-from-home", icon: "home" },
  { label: "Performance Report", href: "/employee/performance-report", icon: "performance" },
  { label: "Policies", href: "/employee/policies", icon: "policy" },
] as const;

export default function EmployeeSidebar({
  collapsed,
  onToggle,
  onClose,
  onNavigate,
  returnTo,
}: SidebarCollapseProps & {
  onNavigate?: () => void;
  returnTo?: { href: string; label: string };
}) {
  const pathname = usePathname();
  return (
    <nav aria-label="Employee navigation" className={`flex h-full flex-col justify-between overflow-y-auto ${collapsed ? "p-3" : "p-4"}`}>
      <div>
        <SidebarHeader collapsed={collapsed} onToggle={onToggle} onClose={onClose} workspaceLabel="Employee workspace" />
        {returnTo && <Link href={returnTo.href} onClick={onNavigate} aria-label={`Return to ${returnTo.label}`} title={collapsed ? `Return to ${returnTo.label}` : undefined} className={`mb-4 flex min-h-10 items-center rounded-xl border border-white/15 bg-white/5 px-3 text-xs font-semibold text-white hover:bg-white/10 ${collapsed ? "justify-center" : "gap-2"}`}><span aria-hidden="true">↩</span><span className={collapsed ? "sr-only" : ""}>Return to {returnTo.label}</span></Link>}
        <ul className="space-y-1">
          {ITEMS.map((item) => {
            const href = item.href;
            const active = href === "/employee" ? pathname === href : pathname.startsWith(href);
            const content = <><SidebarIcon name={item.icon} /><span className={collapsed ? "sr-only" : "truncate"}>{item.label}</span></>;
            return <li key={item.label}>
              <Link href={href} onClick={onNavigate} aria-current={active ? "page" : undefined} aria-label={collapsed ? item.label : undefined} title={collapsed ? item.label : undefined} className={`flex min-h-11 items-center gap-3 rounded-xl px-3 text-sm font-medium transition-colors focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-300 ${collapsed ? "justify-center" : ""} ${active ? "bg-[#3B82F6] text-white shadow-sm" : "text-slate-100 hover:bg-white/10 hover:text-white"}`}>
                {content}
              </Link>
            </li>;
          })}
        </ul>
      </div>
    </nav>
  );
}
