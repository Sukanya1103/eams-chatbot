import { NextRequest, NextResponse } from "next/server";
import { cookies } from "next/headers";
import { AUTH_COOKIE_NAME } from "@/lib/auth/session";

const BACKEND_URL = process.env.BACKEND_URL ?? "http://localhost:8081";

export async function PATCH(request: NextRequest, context: { params: Promise<{ id: string }> }) {
  const token = (await cookies()).get(AUTH_COOKIE_NAME)?.value;
  if (!token) return NextResponse.json({ message: "Not authenticated" }, { status: 401 });

  let body: unknown;
  try { body = await request.json(); }
  catch { return NextResponse.json({ message: "Invalid request body" }, { status: 400 }); }
  if (!body || typeof body !== "object" || !("approve" in body) || typeof body.approve !== "boolean") {
    return NextResponse.json({ message: "Review decision is required" }, { status: 400 });
  }
  const { id } = await context.params;
  const decision = body.approve ? "approve" : "reject";
  const comments = "comments" in body && typeof body.comments === "string" ? body.comments : undefined;
  const response = await fetch(`${BACKEND_URL}/api/work-from-home/${encodeURIComponent(id)}/${decision}`, {
    method: "PATCH",
    headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` },
    body: JSON.stringify({ comments }),
  });
  const data = await response.json().catch(() => null);
  return NextResponse.json(data ?? { message: "Unable to read backend response" }, { status: response.status });
}
