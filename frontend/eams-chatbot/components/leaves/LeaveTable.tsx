// components/leaves/LeaveTable.tsx
// Shared leave table supporting the two-level approval workflow:
// Employee -> Manager (PENDING_MANAGER -> PENDING_HR / REJECTED_BY_MANAGER)
//          -> HR      (PENDING_HR      -> APPROVED   / REJECTED_BY_HR)

"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { approveLeave, rejectLeave } from "@/lib/api/leaves";
import {
  getLeaveStatusLabel,
  isAwaitingHr,
  isAwaitingManager,
  type LeaveResponse,
} from "@/types/leave";

export type LeaveTableMode = "manager" | "hr" | "admin" | "employee";

const STATUS_STYLES: Record<string, string> = {
  PENDING_MANAGER: "bg-amber-50 text-[#D97706] border border-amber-200",
  PENDING: "bg-amber-50 text-[#D97706] border border-amber-200",
  PENDING_HR: "bg-blue-50 text-[#24445F] border border-blue-200",
  APPROVED: "bg-green-50 text-green-700 border border-green-200",
  REJECTED_BY_MANAGER: "bg-red-50 text-red-700 border border-red-200",
  REJECTED_BY_HR: "bg-red-50 text-red-700 border border-red-200",
  REJECTED: "bg-red-50 text-red-700 border border-red-200",
};

function formatDateTime(iso?: string | null): string {
  if (!iso) return "";
  try {
    return new Intl.DateTimeFormat("en-IN", {
      day: "2-digit",
      month: "short",
      year: "numeric",
      hour: "2-digit",
      minute: "2-digit",
    }).format(new Date(iso));
  } catch {
    return iso;
  }
}

export default function LeaveTable({
  leaves,
  readOnly = false,
  showEmployeeName = true,
  showDepartment = false,
  showApprovalDetails = true,
  mode = "employee",
  employeeTheme = true,
}: {
  leaves: LeaveResponse[];
  readOnly?: boolean;
  showEmployeeName?: boolean;
  showDepartment?: boolean;
  showApprovalDetails?: boolean;
  mode?: LeaveTableMode;
  employeeTheme?: boolean;
}) {
  const router = useRouter();
  const [pendingActionId, setPendingActionId] = useState<string | null>(null);
  const [remarksById, setRemarksById] = useState<Record<string, string>>({});
  const [feedback, setFeedback] = useState<{ type: "success" | "error"; text: string } | null>(null);

  function canAct(leave: LeaveResponse): boolean {
    if (readOnly) return false;
    if (mode === "manager") return isAwaitingManager(leave.status);
    if (mode === "hr" || mode === "admin") return isAwaitingHr(leave.status);
    return false;
  }

  async function handleDecision(leaveId: string, approve: boolean) {
    setPendingActionId(leaveId);
    setFeedback(null);
    const remarks = remarksById[leaveId]?.trim() || undefined;
    try {
      if (approve) {
        await approveLeave(leaveId, remarks);
        setFeedback({
          type: "success",
          text:
            mode === "manager"
              ? "Leave request approved and forwarded to HR for final approval."
              : "Leave request has been finally approved.",
        });
      } else {
        await rejectLeave(leaveId, remarks);
        setFeedback({
          type: "success",
          text:
            mode === "manager"
              ? "Leave request rejected by Manager."
              : "Leave request rejected by HR.",
        });
      }
      setRemarksById((prev) => {
        const next = { ...prev };
        delete next[leaveId];
        return next;
      });
      router.refresh();
    } catch (err) {
      setFeedback({
        type: "error",
        text: err instanceof Error ? err.message : "Action failed. Please try again.",
      });
    } finally {
      setPendingActionId(null);
    }
  }

  const hasAnyAction = leaves.some(canAct);

  return (
    <div className="space-y-3">
      {feedback && (
        <div
          role={feedback.type === "error" ? "alert" : "status"}
          className={`rounded-lg border px-4 py-2.5 text-sm ${
            feedback.type === "success"
              ? "border-green-200 bg-green-50 text-green-800"
              : "border-red-200 bg-red-50 text-red-700"
          }`}
        >
          {feedback.text}
        </div>
      )}

      {leaves.length === 0 ? (
        <div
          className={`rounded-xl border border-dashed p-8 text-center text-sm ${
            employeeTheme
              ? "border-slate-300 bg-white/60 text-slate-600"
              : "border-slate-300 text-slate-500"
          }`}
        >
          No leave requests to show.
        </div>
      ) : (
        <div
          className={`overflow-x-auto rounded-xl border border-slate-200 bg-white`}
        >
          <table className="w-full min-w-[780px] text-sm">
            <thead
              className={`${
                employeeTheme ? "bg-[#F4F7FA] text-slate-600" : "bg-slate-50 text-slate-500"
              } text-left text-xs font-semibold uppercase tracking-wide`}
            >
              <tr>
                {showEmployeeName && <th className="px-4 py-3">Employee</th>}
                {showDepartment && <th className="px-4 py-3">Department</th>}
                <th className="px-4 py-3">Type</th>
                <th className="px-4 py-3">Dates</th>
                <th className="px-4 py-3">Reason</th>
                <th className="px-4 py-3">Status</th>
                {showApprovalDetails && <th className="px-4 py-3">Approval details</th>}
                {hasAnyAction && <th className="px-4 py-3">Action</th>}
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 text-slate-700">
              {leaves.map((leave) => {
                const actionable = canAct(leave);
                return (
                  <tr key={leave.leaveId} className="hover:bg-slate-50/80">
                    {showEmployeeName && (
                      <td className="px-4 py-3 align-top">
                        <p className="font-medium text-[#1F2937]">{leave.employeeName}</p>
                        <p className="text-[11px] text-slate-500">{leave.employeeId}</p>
                      </td>
                    )}
                    {showDepartment && (
                      <td className="px-4 py-3 align-top text-slate-600">
                        {leave.department || "—"}
                      </td>
                    )}
                    <td className="px-4 py-3 align-top text-slate-600">
                      <p>{leave.type}</p>
                      {leave.halfDay && (
                        <span className="text-[11px] text-slate-500">Half day</span>
                      )}
                    </td>
                    <td className="px-4 py-3 align-top text-slate-600">
                      <p className="whitespace-nowrap">
                        {leave.startDate} → {leave.endDate}
                      </p>
                      {leave.submittedAt && (
                        <p className="text-[11px] text-slate-400">
                          Applied {formatDateTime(leave.submittedAt)}
                        </p>
                      )}
                    </td>
                    <td className="max-w-[220px] px-4 py-3 align-top text-slate-600">
                      <p className="break-words">{leave.reason}</p>
                    </td>
                    <td className="px-4 py-3 align-top">
                      <span
                        className={`inline-block whitespace-nowrap rounded-full px-2.5 py-1 text-xs font-medium ${
                          STATUS_STYLES[leave.status] ?? "bg-slate-100 text-slate-700"
                        }`}
                      >
                        {getLeaveStatusLabel(leave.status)}
                      </span>
                    </td>
                    {showApprovalDetails && (
                      <td className="max-w-[220px] px-4 py-3 align-top text-xs text-slate-600">
                        <div className="space-y-1">
                          {leave.managerName && (
                            <p>
                              <span className="font-semibold text-slate-700">Manager:</span>{" "}
                              {leave.managerName}
                              {leave.managerDecision ? ` (${leave.managerDecision})` : ""}
                            </p>
                          )}
                          {leave.managerApprovedAt && (
                            <p className="text-[11px] text-slate-500">
                              Approved {formatDateTime(leave.managerApprovedAt)}
                            </p>
                          )}
                          {leave.managerRejectedAt && (
                            <p className="text-[11px] text-red-600">
                              Rejected {formatDateTime(leave.managerRejectedAt)}
                            </p>
                          )}
                          {leave.managerRemarks && (
                            <p className="text-[11px] italic text-slate-600">
                              “{leave.managerRemarks}”
                            </p>
                          )}
                          {leave.hrApprovedBy && (
                            <p>
                              <span className="font-semibold text-slate-700">HR:</span>{" "}
                              {leave.hrApprovedBy}
                            </p>
                          )}
                          {leave.hrApprovedAt && (
                            <p className="text-[11px] text-green-700">
                              Final approved {formatDateTime(leave.hrApprovedAt)}
                            </p>
                          )}
                          {leave.hrRejectedAt && (
                            <p className="text-[11px] text-red-600">
                              HR rejected {formatDateTime(leave.hrRejectedAt)}
                            </p>
                          )}
                          {leave.hrRemarks && (
                            <p className="text-[11px] italic text-slate-600">
                              “{leave.hrRemarks}”
                            </p>
                          )}
                          {!leave.managerName &&
                            !leave.managerRemarks &&
                            !leave.hrApprovedBy &&
                            !leave.hrRemarks && (
                              <span className="text-slate-400">Awaiting review</span>
                            )}
                        </div>
                      </td>
                    )}
                    {hasAnyAction && (
                      <td className="px-4 py-3 align-top">
                        {actionable && (
                          <div className="flex min-w-[180px] flex-col gap-1.5">
                            <input
                              type="text"
                              value={remarksById[leave.leaveId] ?? ""}
                              onChange={(e) =>
                                setRemarksById((prev) => ({
                                  ...prev,
                                  [leave.leaveId]: e.target.value,
                                }))
                              }
                              placeholder="Optional remarks…"
                              maxLength={1000}
                              className="w-full rounded-md border border-slate-300 px-2 py-1 text-xs text-slate-800 placeholder:text-slate-400 focus:border-blue-500 focus:outline-none"
                            />
                            <div className="flex gap-2">
                              <button
                                type="button"
                                onClick={() => handleDecision(leave.leaveId, true)}
                                disabled={pendingActionId === leave.leaveId}
                                className="flex-1 rounded-md bg-[#3B82F6] px-2.5 py-1 text-xs font-medium text-white hover:bg-[#24445F] disabled:opacity-50"
                              >
                                Approve
                              </button>
                              <button
                                type="button"
                                onClick={() => handleDecision(leave.leaveId, false)}
                                disabled={pendingActionId === leave.leaveId}
                                className="flex-1 rounded-md border border-slate-300 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                              >
                                Reject
                              </button>
                            </div>
                          </div>
                        )}
                      </td>
                    )}
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
