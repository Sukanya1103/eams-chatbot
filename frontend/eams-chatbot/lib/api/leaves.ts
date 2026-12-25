// lib/api/leaves.ts

import type { ApplyLeaveRequest, LeaveResponse } from "@/types/leave";

export async function approveLeave(
  leaveId: string,
  remarks?: string
): Promise<LeaveResponse | null> {
  const res = await fetch(`/api/leaves/${leaveId}/approve`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(remarks ? { remarks } : {}),
  });
  const data = await res.json().catch(() => null);
  if (!res.ok) {
    throw new Error(
      typeof data?.message === "string" ? data.message : "Failed to approve leave"
    );
  }
  return data;
}

export async function rejectLeave(
  leaveId: string,
  remarks?: string
): Promise<LeaveResponse | null> {
  const res = await fetch(`/api/leaves/${leaveId}/reject`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(remarks ? { remarks } : {}),
  });
  const data = await res.json().catch(() => null);
  if (!res.ok) {
    throw new Error(
      typeof data?.message === "string" ? data.message : "Failed to reject leave"
    );
  }
  return data;
}

async function responseMessage(res: Response, fallback: string): Promise<string> {
  const data = await res.json().catch(() => null);
  return typeof data?.message === "string" ? data.message : fallback;
}

export async function applyLeave(data: ApplyLeaveRequest): Promise<void> {
  const res = await fetch("/api/leaves", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify(data),
  });

  if (!res.ok) {
    const errorText = await responseMessage(res, "");
    throw new Error(
      errorText || `Failed to submit leave request (${res.status})`
    );
  }
}
