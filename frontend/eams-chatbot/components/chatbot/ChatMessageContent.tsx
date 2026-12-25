"use client";

import { useState, type ReactNode } from "react";
import type { ActionConfirmationDto } from "@/types/chat";

type ChartDatum = {
  label: string;
  value: number;
};

type ChartSpec = {
  type: "bar" | "pie" | "line";
  title?: string;
  data: ChartDatum[];
};

const PALETTE = [
  "#3B82F6",
  "#24445F",
  "#10B981",
  "#F59E0B",
  "#6366F1",
  "#EF4444",
  "#0EA5E9",
  "#8B5CF6",
];

function parseChartSpec(raw: string): ChartSpec | null {
  try {
    const parsed = JSON.parse(raw.trim());
    if (!parsed || typeof parsed !== "object") return null;
    const type = parsed.type === "pie" || parsed.type === "line" ? parsed.type : "bar";
    if (!Array.isArray(parsed.data) || parsed.data.length === 0) return null;
    const data: ChartDatum[] = parsed.data
      .map((item: unknown) => {
        if (!item || typeof item !== "object") return null;
        const rec = item as Record<string, unknown>;
        const label = String(rec.label ?? "").trim();
        const value = Number(rec.value);
        if (!label || !Number.isFinite(value)) return null;
        return { label, value };
      })
      .filter((d: ChartDatum | null): d is ChartDatum => d !== null);
    if (data.length === 0) return null;
    const title = typeof parsed.title === "string" ? parsed.title.trim() : undefined;
    return { type, title, data };
  } catch {
    return null;
  }
}

function BarChartView({ spec }: { spec: ChartSpec }) {
  const max = Math.max(...spec.data.map((d) => Math.max(0, d.value)), 1);
  return (
    <div className="my-2 rounded-lg border border-slate-200 bg-white p-3 text-[#1F2937]">
      {spec.title && <p className="mb-2 text-xs font-semibold text-[#24445F]">{spec.title}</p>}
      <div className="space-y-2">
        {spec.data.map((item, idx) => {
          const pct = Math.max(0, Math.min(100, (Math.max(0, item.value) / max) * 100));
          return (
            <div key={`${item.label}-${idx}`} className="space-y-0.5">
              <div className="flex items-center justify-between gap-2 text-[11px]">
                <span className="truncate font-medium text-slate-700" title={item.label}>
                  {item.label}
                </span>
                <span className="shrink-0 font-semibold tabular-nums text-slate-900">
                  {item.value}
                </span>
              </div>
              <div className="h-3 w-full overflow-hidden rounded-full bg-slate-100">
                <div
                  className="h-full rounded-full transition-all"
                  style={{
                    width: `${pct}%`,
                    backgroundColor: PALETTE[idx % PALETTE.length],
                  }}
                />
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}

function PieChartView({ spec }: { spec: ChartSpec }) {
  const total = spec.data.reduce((sum, d) => sum + Math.max(0, d.value), 0);
  if (total <= 0) return <BarChartView spec={spec} />;

  const size = 128;
  const cx = size / 2;
  const cy = size / 2;
  const r = 46;
  const circumference = 2 * Math.PI * r;
  let offset = 0;

  return (
    <div className="my-2 rounded-lg border border-slate-200 bg-white p-3 text-[#1F2937]">
      {spec.title && <p className="mb-2 text-xs font-semibold text-[#24445F]">{spec.title}</p>}
      <div className="flex flex-wrap items-center gap-3">
        <svg width={size} height={size} viewBox={`0 0 ${size} ${size}`} className="shrink-0" role="img" aria-label={spec.title ?? "Pie chart"}>
          <circle cx={cx} cy={cy} r={r} fill="none" stroke="#E2E8F0" strokeWidth="22" />
          {spec.data.map((item, idx) => {
            const frac = Math.max(0, item.value) / total;
            const dash = frac * circumference;
            const currentOffset = offset;
            offset += dash;
            return (
              <circle
                key={`${item.label}-${idx}`}
                cx={cx}
                cy={cy}
                r={r}
                fill="none"
                stroke={PALETTE[idx % PALETTE.length]}
                strokeWidth="22"
                strokeDasharray={`${dash} ${circumference - dash}`}
                strokeDashoffset={-currentOffset}
                transform={`rotate(-90 ${cx} ${cy})`}
              >
                <title>{`${item.label}: ${item.value} (${Math.round(frac * 100)}%)`}</title>
              </circle>
            );
          })}
          <text x={cx} y={cy + 4} textAnchor="middle" className="fill-slate-800 text-xs font-bold">
            {total}
          </text>
        </svg>
        <ul className="min-w-[110px] flex-1 space-y-1 text-[11px]">
          {spec.data.map((item, idx) => {
            const pct = Math.round((Math.max(0, item.value) / total) * 100);
            return (
              <li key={`${item.label}-${idx}`} className="flex items-center justify-between gap-2">
                <span className="flex min-w-0 items-center gap-1.5">
                  <span
                    className="h-2.5 w-2.5 shrink-0 rounded-sm"
                    style={{ backgroundColor: PALETTE[idx % PALETTE.length] }}
                  />
                  <span className="truncate text-slate-700" title={item.label}>{item.label}</span>
                </span>
                <span className="shrink-0 tabular-nums font-medium text-slate-900">
                  {item.value} ({pct}%)
                </span>
              </li>
            );
          })}
        </ul>
      </div>
    </div>
  );
}

function LineChartView({ spec }: { spec: ChartSpec }) {
  const width = 280;
  const height = 140;
  const padX = 26;
  const padY = 18;
  const plotW = width - padX * 2;
  const plotH = height - padY * 2;
  const max = Math.max(...spec.data.map((d) => d.value), 1);
  const min = Math.min(...spec.data.map((d) => d.value), 0);
  const span = Math.max(max - min, 1);

  const points = spec.data.map((d, i) => {
    const x = spec.data.length === 1 ? width / 2 : padX + (i / (spec.data.length - 1)) * plotW;
    const y = padY + plotH - ((d.value - min) / span) * plotH;
    return { ...d, x, y };
  });

  const polyline = points.map((p) => `${p.x},${p.y}`).join(" ");

  return (
    <div className="my-2 rounded-lg border border-slate-200 bg-white p-3 text-[#1F2937]">
      {spec.title && <p className="mb-2 text-xs font-semibold text-[#24445F]">{spec.title}</p>}
      <div className="overflow-x-auto">
        <svg width={width} height={height} viewBox={`0 0 ${width} ${height}`} className="max-w-full" role="img" aria-label={spec.title ?? "Line graph"}>
          {[0, 0.5, 1].map((t) => {
            const y = padY + plotH * (1 - t);
            const val = Math.round(min + span * t);
            return (
              <g key={t}>
                <line x1={padX} y1={y} x2={width - padX} y2={y} stroke="#E2E8F0" strokeWidth="1" />
                <text x={padX - 4} y={y + 3} textAnchor="end" className="fill-slate-400 text-[9px]">
                  {val}
                </text>
              </g>
            );
          })}
          <polyline fill="none" stroke="#3B82F6" strokeWidth="2.5" strokeLinejoin="round" strokeLinecap="round" points={polyline} />
          {points.map((p, idx) => (
            <g key={`${p.label}-${idx}`}>
              <circle cx={p.x} cy={p.y} r="3.5" fill="#24445F">
                <title>{`${p.label}: ${p.value}`}</title>
              </circle>
              <text x={p.x} y={height - 3} textAnchor="middle" className="fill-slate-500 text-[8.5px]">
                {p.label.length > 8 ? `${p.label.slice(0, 7)}…` : p.label}
              </text>
            </g>
          ))}
        </svg>
      </div>
    </div>
  );
}

function ChartView({ spec }: { spec: ChartSpec }) {
  if (spec.type === "pie") return <PieChartView spec={spec} />;
  if (spec.type === "line") return <LineChartView spec={spec} />;
  return <BarChartView spec={spec} />;
}

function isTableSeparator(line: string): boolean {
  const trimmed = line.trim();
  return /^\|?[\s:-]+\|[\s|:-]+\|?$/.test(trimmed);
}

function splitTableRow(line: string): string[] {
  return line
    .trim()
    .replace(/^\|/, "")
    .replace(/\|$/, "")
    .split("|")
    .map((cell) => cell.trim());
}

function renderInlineBold(text: string): ReactNode {
  const parts = text.split(/(\*\*[^*]+\*\*)/g);
  return parts.map((part, idx) => {
    if (part.startsWith("**") && part.endsWith("**") && part.length > 4) {
      return (
        <strong key={idx} className="font-semibold">
          {part.slice(2, -2)}
        </strong>
      );
    }
    return part;
  });
}

function renderTextAndTables(block: string, keyPrefix: string): ReactNode[] {
  const lines = block.split("\n");
  const nodes: ReactNode[] = [];
  let i = 0;

  while (i < lines.length) {
    if (
      i + 1 < lines.length &&
      lines[i].includes("|") &&
      isTableSeparator(lines[i + 1])
    ) {
      const headers = splitTableRow(lines[i]);
      const rows: string[][] = [];
      i += 2;
      while (i < lines.length && lines[i].includes("|") && lines[i].trim() !== "") {
        rows.push(splitTableRow(lines[i]));
        i++;
      }
      nodes.push(
        <div key={`${keyPrefix}-tbl-${i}`} className="my-2 overflow-x-auto rounded-lg border border-slate-200 bg-white">
          <table className="min-w-full border-collapse text-left text-xs text-[#1F2937]">
            <thead className="bg-slate-100 text-[#24445F]">
              <tr>
                {headers.map((h, hIdx) => (
                  <th key={hIdx} className="whitespace-nowrap border-b border-slate-200 px-2.5 py-1.5 font-semibold">
                    {renderInlineBold(h)}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {rows.map((row, rIdx) => (
                <tr key={rIdx} className={rIdx % 2 === 1 ? "bg-slate-50/70" : "bg-white"}>
                  {headers.map((_, cIdx) => (
                    <td key={cIdx} className="border-b border-slate-100 px-2.5 py-1.5 align-top">
                      {renderInlineBold(row[cIdx] ?? "")}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      );
      continue;
    }

    const start = i;
    while (
      i < lines.length &&
      !(i + 1 < lines.length && lines[i].includes("|") && isTableSeparator(lines[i + 1]))
    ) {
      i++;
    }
    const textChunk = lines.slice(start, i).join("\n").trim();
    if (textChunk) {
      nodes.push(
        <div key={`${keyPrefix}-txt-${start}`} className="whitespace-pre-wrap break-words leading-relaxed">
          {renderInlineBold(textChunk)}
        </div>
      );
    }
  }

  return nodes;
}

export function ActionConfirmationCard({
  action,
  disabled = false,
  onConfirm,
  onCancel,
}: {
  action: ActionConfirmationDto;
  disabled?: boolean;
  onConfirm: (confirmationId: string, remarks?: string) => void;
  onCancel: (confirmationId: string) => void;
}) {
  const [remarks, setRemarks] = useState("");
  const isPending = action.status === "PENDING";
  const showRemarks =
    isPending &&
    action.actionType !== "APPLY_LEAVE";

  return (
    <div className="mt-2.5 rounded-xl border border-blue-200 bg-white p-3.5 text-[#1F2937] shadow-sm">
      <div className="flex items-start justify-between gap-2">
        <p className="text-xs font-bold uppercase tracking-wide text-[#24445F]">
          {action.title}
        </p>
        <span
          className={`shrink-0 rounded-full px-2 py-0.5 text-[10px] font-semibold ${
            action.status === "EXECUTED"
              ? "bg-green-50 text-green-700"
              : action.status === "CANCELLED"
                ? "bg-slate-100 text-slate-600"
                : "bg-amber-50 text-amber-700"
          }`}
        >
          {action.status === "PENDING" ? "Awaiting confirmation" : action.status}
        </span>
      </div>

      {action.summary && (
        <p className="mt-1 text-xs text-slate-600">{action.summary}</p>
      )}

      {action.details && Object.keys(action.details).length > 0 && (
        <dl className="mt-2.5 space-y-1 rounded-lg bg-slate-50 p-2.5 text-xs">
          {Object.entries(action.details).map(([label, value]) => (
            <div key={label} className="flex flex-wrap justify-between gap-x-3 gap-y-0.5">
              <dt className="font-medium text-slate-500">{label}</dt>
              <dd className="max-w-[65%] break-words text-right font-semibold text-slate-800">
                {value}
              </dd>
            </div>
          ))}
        </dl>
      )}

      {showRemarks && (
        <input
          type="text"
          value={remarks}
          onChange={(e) => setRemarks(e.target.value)}
          disabled={disabled}
          placeholder="Optional remarks…"
          maxLength={1000}
          className="mt-2.5 w-full rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs text-slate-800 placeholder:text-slate-400 focus:border-blue-500 focus:outline-none disabled:opacity-50"
        />
      )}

      {isPending && (
        <div className="mt-3 flex gap-2">
          <button
            type="button"
            disabled={disabled}
            onClick={() => onConfirm(action.confirmationId, remarks.trim() || undefined)}
            className="flex-1 rounded-lg bg-[#3B82F6] px-3 py-1.5 text-xs font-semibold text-white transition hover:bg-[#24445F] disabled:opacity-50"
          >
            {action.confirmLabel || "Confirm"}
          </button>
          <button
            type="button"
            disabled={disabled}
            onClick={() => onCancel(action.confirmationId)}
            className="flex-1 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 transition hover:bg-slate-50 disabled:opacity-50"
          >
            Cancel
          </button>
        </div>
      )}
    </div>
  );
}

export default function ChatMessageContent({ content }: { content: string }) {
  const regex = /```chart\s*([\s\S]*?)```/gi;
  const nodes: ReactNode[] = [];
  let lastIndex = 0;
  let match: RegExpExecArray | null;
  let blockIdx = 0;

  while ((match = regex.exec(content)) !== null) {
    if (match.index > lastIndex) {
      nodes.push(...renderTextAndTables(content.slice(lastIndex, match.index), `pre-${blockIdx}`));
    }
    const spec = parseChartSpec(match[1]);
    if (spec) {
      nodes.push(<ChartView key={`chart-${blockIdx}`} spec={spec} />);
    } else {
      nodes.push(
        <div key={`raw-${blockIdx}`} className="whitespace-pre-wrap break-words leading-relaxed">
          {match[0]}
        </div>
      );
    }
    lastIndex = regex.lastIndex;
    blockIdx++;
  }

  if (lastIndex < content.length) {
    nodes.push(...renderTextAndTables(content.slice(lastIndex), `post-${blockIdx}`));
  }

  return <div className="space-y-1.5">{nodes}</div>;
}
