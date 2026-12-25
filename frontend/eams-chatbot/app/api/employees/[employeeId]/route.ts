import { NextRequest, NextResponse } from "next/server";
import { cookies } from "next/headers";
import { AUTH_COOKIE_NAME } from "@/lib/auth/session";

const BACKEND_URL = process.env.BACKEND_URL ?? "http://localhost:8081";

async function forward(request: NextRequest, employeeId: string, method: "PUT" | "DELETE" | "PATCH") {
  const token = (await cookies()).get(AUTH_COOKIE_NAME)?.value;
  if (!token) return NextResponse.json({ message: "Not authenticated" }, { status: 401 });

  let body: string | undefined;
  if (method === "PUT" || method === "PATCH") {
    try { body = JSON.stringify(await request.json()); }
    catch { return NextResponse.json({ message: "Invalid request body" }, { status: 400 }); }
  }

  const response = await fetch(`${BACKEND_URL}/api/employees/${encodeURIComponent(employeeId)}`, {
    method,
    headers: { Authorization: `Bearer ${token}`, ...(body ? { "Content-Type": "application/json" } : {}) },
    body,
  });
  if (response.status === 204) return new NextResponse(null, { status: 204 });
  const data = await response.json().catch(() => null);
  return NextResponse.json(data ?? { message: "Unable to read backend response" }, { status: response.status });
}

export async function PUT(request: NextRequest, context: { params: Promise<{ employeeId: string }> }) {
  return forward(request, (await context.params).employeeId, "PUT");
}

export async function DELETE(request: NextRequest, context: { params: Promise<{ employeeId: string }> }) {
  return forward(request, (await context.params).employeeId, "DELETE");
}

export async function PATCH(request: NextRequest, context: { params: Promise<{ employeeId: string }> }) {
  const employeeId = (await context.params).employeeId;
  const token = (await cookies()).get(AUTH_COOKIE_NAME)?.value;
  if (!token) return NextResponse.json({ message: "Not authenticated" }, { status: 401 });
  const body = await request.json().catch(() => null);
  if (!body || !Array.isArray(body.directReportIds) || body.directReportIds.some((id: unknown) => typeof id !== "string")) {
    return NextResponse.json({ message: "Invalid promotion request" }, { status: 400 });
  }
  const response = await fetch(`${BACKEND_URL}/api/employees/${encodeURIComponent(employeeId)}/promote-manager`, {
    method: "PATCH", headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" },
    body: JSON.stringify({ directReportIds: body.directReportIds.join(",") }),
  });
  const data = await response.json().catch(() => null);
  return NextResponse.json(data ?? { message: "Unable to read backend response" }, { status: response.status });
}
