// types/leave.ts

export type LeaveStatus =
  | "PENDING_MANAGER"
  | "PENDING_HR"
  | "APPROVED"
  | "REJECTED_BY_MANAGER"
  | "REJECTED_BY_HR"
  | "PENDING" // legacy compatibility
  | "REJECTED"; // legacy compatibility

export type LeaveType = "SICK" | "CASUAL" | "EARNED" | "UNPAID" | "OTHER";

export interface LeaveAuditEntry {
  action: string;
  fromStatus?: string | null;
  toStatus?: string | null;
  actorId?: string | null;
  actorEmail?: string | null;
  actorName?: string | null;
  actorRole?: string | null;
  remarks?: string | null;
  timestamp?: string | null;
}

export interface LeaveResponse {
  leaveId: string;
  employeeId: string;
  employeeName: string;
  department?: string | null;
  type: LeaveType;
  startDate: string; // ISO date
  endDate: string; // ISO date
  reason: string;
  halfDay?: boolean;
  submittedAt?: string;
  status: LeaveStatus;

  managerId?: string | null;
  managerName?: string | null;
  managerDecision?: string | null;
  managerApprovedAt?: string | null;
  managerRejectedAt?: string | null;
  managerRemarks?: string | null;

  hrApprovedBy?: string | null;
  hrApprovedById?: string | null;
  hrApprovedAt?: string | null;
  hrRejectedAt?: string | null;
  hrRemarks?: string | null;

  approvedBy?: string | null;
  reviewerComments?: string | null;
  auditTrail?: LeaveAuditEntry[];
}

export interface ApplyLeaveRequest {
  type: LeaveType;
  startDate: string;
  endDate: string;
  reason: string;
  halfDay: boolean;
}

export function getLeaveStatusLabel(status: LeaveStatus): string {
  switch (status) {
    case "PENDING_MANAGER":
    case "PENDING":
      return "Pending Manager Approval";
    case "PENDING_HR":
      return "Pending HR Approval";
    case "APPROVED":
      return "Approved";
    case "REJECTED_BY_MANAGER":
      return "Rejected by Manager";
    case "REJECTED_BY_HR":
      return "Rejected by HR";
    case "REJECTED":
      return "Rejected";
    default:
      return status;
  }
}

export function isAwaitingManager(status: LeaveStatus): boolean {
  return status === "PENDING_MANAGER" || status === "PENDING";
}

export function isAwaitingHr(status: LeaveStatus): boolean {
  return status === "PENDING_HR";
}

export function isPendingAny(status: LeaveStatus): boolean {
  return status === "PENDING_MANAGER" || status === "PENDING_HR" || status === "PENDING";
}
