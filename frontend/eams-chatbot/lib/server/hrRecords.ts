import "server-only";
import { cookies } from "next/headers";
import { AUTH_COOKIE_NAME } from "@/lib/auth/session";
const BACKEND_URL = process.env.BACKEND_URL ?? "http://localhost:8081";
export type HrRecord = { id: string; kind: string; data: Record<string, unknown>; createdAt: string; updatedAt: string };

async function safeFetchHrRecords(path: string): Promise<HrRecord[]> {
  const token = (await cookies()).get(AUTH_COOKIE_NAME)?.value;
  if (!token) return [];
  try {
    const response = await fetch(`${BACKEND_URL}${path}`, {
      headers: { Authorization: `Bearer ${token}` },
      cache: "no-store",
    });
    return response.ok ? response.json() : [];
  } catch {
    return [];
  }
}

export async function getHrRecords(kind: string): Promise<HrRecord[]> {
  return safeFetchHrRecords(`/api/hr/records/${kind}`);
}
export async function getHrRecord(kind: string, id: string): Promise<HrRecord | null> {
  return (await getHrRecords(kind)).find((record) => record.id === id) ?? null;
}
export async function getPublishedHolidays(): Promise<HrRecord[]> {
  return safeFetchHrRecords("/api/hr/records/public/holidays");
}
export async function getPublishedAnnouncements(): Promise<HrRecord[]> {
  return safeFetchHrRecords("/api/hr/records/public/announcements");
}
