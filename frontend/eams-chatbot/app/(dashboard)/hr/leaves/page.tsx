// app/(dashboard)/hr/leaves/page.tsx

import { getLeaves } from "@/lib/server/leaves";
import LeaveTable from "@/components/leaves/LeaveTable";
import { isAwaitingHr, isAwaitingManager } from "@/types/leave";

export default async function HrLeavesPage() {
  const leaves = await getLeaves();
  const pendingHr = leaves.filter((l) => isAwaitingHr(l.status));
  const awaitingManager = leaves.filter((l) => isAwaitingManager(l.status));
  const completed = leaves.filter(
    (l) => !isAwaitingHr(l.status) && !isAwaitingManager(l.status)
  );

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-xl font-semibold text-slate-900">Leave management</h1>
        <p className="mt-1 text-sm text-slate-500">
          {pendingHr.length} manager-approved {pendingHr.length === 1 ? "request" : "requests"} awaiting HR final approval.
        </p>
      </div>

      <section className="space-y-3">
        <div>
          <h2 className="text-sm font-semibold uppercase tracking-wide text-[#24445F]">
            Pending HR Approval ({pendingHr.length})
          </h2>
          <p className="text-xs text-slate-500">
            Only requests approved by the assigned reporting manager can receive final HR approval.
          </p>
        </div>
        <LeaveTable leaves={pendingHr} mode="hr" showDepartment />
      </section>

      <section className="space-y-3">
        <div>
          <h2 className="text-sm font-semibold uppercase tracking-wide text-amber-700">
            Awaiting Manager Approval ({awaitingManager.length})
          </h2>
          <p className="text-xs text-slate-500">
            Read-only until the reporting manager approves each request.
          </p>
        </div>
        <LeaveTable leaves={awaitingManager} mode="hr" readOnly showDepartment />
      </section>

      <section className="space-y-3">
        <div>
          <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-600">
            Decision History ({completed.length})
          </h2>
        </div>
        <LeaveTable leaves={completed} mode="hr" readOnly showDepartment />
      </section>
    </div>
  );
}
