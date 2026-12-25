import CompensationReviewQueue from "@/components/compensation/CompensationReviewQueue";

export default function HrCompensationPage() {
  return <div>
    <header className="rounded-2xl border border-slate-200 bg-white p-6 shadow-lg">
      <p className="text-xs font-bold uppercase tracking-[0.16em] text-[#3B82F6]">People operations</p>
      <h1 className="mt-2 text-2xl font-bold text-[#1F2937]">Comp-off and overtime requests</h1>
      <p className="mt-1 text-sm text-[#64748B]">Review requests verified against recorded attendance and the configured compensation policy.</p>
    </header>
    <CompensationReviewQueue />
  </div>;
}
