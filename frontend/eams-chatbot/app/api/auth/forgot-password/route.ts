import { NextRequest, NextResponse } from "next/server";

const BACKEND_URL = process.env.BACKEND_URL ?? "http://localhost:8081";

export async function POST(request: NextRequest) {
  const body = await request.json().catch(() => null);
  try {
    const res = await fetch(`${BACKEND_URL}/api/auth/forgot-password`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(body ?? {}),
    });
    const data = await res.json().catch(() => null);
    return NextResponse.json(
      data ?? { message: res.ok ? "Reset link sent if the account exists." : "Request failed." },
      { status: res.status }
    );
  } catch {
    return NextResponse.json(
      { message: "Unable to reach the server right now. Please try again." },
      { status: 502 }
    );
  }
}
