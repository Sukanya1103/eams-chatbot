// app/(dashboard)/manager/team-leaves/page.tsx

import { getLeaves } from "@/lib/server/leaves";
import LeaveTable from "@/components/leaves/LeaveTable";
import { isAwaitingManager } from "@/types/leave";

export default async function ManagerTeamLeavesPage() {
  const leaves = await getLeaves();
  const pendingManager = leaves.filter((l) => isAwaitingManager(l.status));
  const processed = leaves.filter((l) => !isAwaitingManager(l.status));

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-xl font-semibold text-slate-900">Team leave requests</h1>
        <p className="mt-1 text-sm text-slate-500">
          {pendingManager.length} {pendingManager.length === 1 ? "request" : "requests"} awaiting your decision.
          Approving forwards the request to HR for final approval.
        </p>
      </div>

      <section className="space-y-3">
        <div>
          <h2 className="text-sm font-semibold uppercase tracking-wide text-[#24445F]">
            Pending Manager Approval ({pendingManager.length})
          </h2>
        </div>
        <LeaveTable
          leaves={pendingManager}
          mode="manager"
          showDepartment
          showApprovalDetails={false}
        />
      </section>

      <section className="space-y-3">
        <div>
          <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-600">
            Previously Processed ({processed.length})
          </h2>
        </div>
        <LeaveTable
          leaves={processed}
          mode="manager"
          readOnly
          showDepartment
        />
      </section>
    </div>
  );
}
