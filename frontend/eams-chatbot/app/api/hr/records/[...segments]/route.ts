import { NextRequest, NextResponse } from "next/server";
import { cookies } from "next/headers";
import { AUTH_COOKIE_NAME } from "@/lib/auth/session";

const BACKEND_URL = process.env.BACKEND_URL ?? "http://localhost:8081";
async function proxy(request: NextRequest, context: { params: Promise<{ segments: string[] }> }, method: string) {
  const token = (await cookies()).get(AUTH_COOKIE_NAME)?.value;
  if (!token) return NextResponse.json({ message: "Not authenticated" }, { status: 401 });
  const path = (await context.params).segments.map(encodeURIComponent).join("/");
  const body = method === "POST" || method === "PUT" ? await request.text() : undefined;
  const response = await fetch(`${BACKEND_URL}/api/hr/records/${path}`, { method, headers: { Authorization: `Bearer ${token}`, ...(body ? { "Content-Type": "application/json" } : {}) }, body });
  if (response.status === 204) return new NextResponse(null, { status: 204 });
  const data = await response.json().catch(() => null);
  return NextResponse.json(data, { status: response.status });
}
export const GET = (request: NextRequest, context: { params: Promise<{ segments: string[] }> }) => proxy(request, context, "GET");
export const POST = (request: NextRequest, context: { params: Promise<{ segments: string[] }> }) => proxy(request, context, "POST");
export const PUT = (request: NextRequest, context: { params: Promise<{ segments: string[] }> }) => proxy(request, context, "PUT");
export const DELETE = (request: NextRequest, context: { params: Promise<{ segments: string[] }> }) => proxy(request, context, "DELETE");
