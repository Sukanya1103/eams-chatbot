import "server-only";
import { cookies } from "next/headers";
import { AUTH_COOKIE_NAME } from "@/lib/auth/session";

const BACKEND_URL = process.env.BACKEND_URL ?? "http://localhost:8081";

export type HrDashboard = {
  totalEmployees: number;
  activeEmployees: number;
  inactiveEmployees: number;
  employeesPresentToday: number;
  employeesAbsentToday: number;
  employeesOnLeave: number;
  employeesWorkingFromHome: number;
  pendingLeaveRequests: number;
  pendingCompOffRequests: number;
  pendingWorkFromHomeRequests: number;
  departments: { department: string; employees: number }[];
};

export async function getHrDashboard(): Promise<HrDashboard | null> {
  const token = (await cookies()).get(AUTH_COOKIE_NAME)?.value;
  if (!token) return null;
  const response = await fetch(`${BACKEND_URL}/api/hr/dashboard`, {
    headers: { Authorization: `Bearer ${token}` },
    cache: "no-store",
  });
  if (!response.ok) return null;
  return response.json();
}
