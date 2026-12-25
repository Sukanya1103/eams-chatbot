import HrWorkFromHomeRequests from "@/components/work-from-home/HrWorkFromHomeRequests";
import { getAllWorkFromHomeRequests } from "@/lib/server/workFromHome";

export default async function HrWorkFromHomePage() {
  const requests = await getAllWorkFromHomeRequests();
  const pending = requests.filter((request) => request.status === "PENDING").length;
  return <div>
    <header className="rounded-2xl border border-slate-200 bg-white p-6 shadow-lg">
      <p className="text-xs font-bold uppercase tracking-[0.16em] text-[#3B82F6]">People operations</p>
      <h1 className="mt-2 text-2xl font-bold text-[#1F2937]">Work-from-home requests</h1>
      <p className="mt-1 text-sm text-[#64748B]">{pending} pending {pending === 1 ? "request" : "requests"} · {requests.length} total</p>
    </header>
    <HrWorkFromHomeRequests requests={requests} />
  </div>;
}
