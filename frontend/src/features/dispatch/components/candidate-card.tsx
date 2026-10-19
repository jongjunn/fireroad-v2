"use client";

import { ArrowUpRight } from "lucide-react";

import { cn } from "@/lib/utils";

import { referenceScore } from "../explanation-source";
import type { RouteCandidate } from "../types";

interface CandidateCardProps {
  candidate: RouteCandidate;
  /** 지도에 미리보기 겹쳐 그리는 상태. 이 카드가 선택되었는지. */
  previewing: boolean;
  onPreview: () => void;
  onPromote: () => void;
}

/** 지도 폴리라인 색과 맞추면 카드-지도 시각 매핑이 성립. dispatch-view ROUTE_COLORS 와 동기. */
const RANK_DOT_COLORS = ["#6B9BD1", "#f59e0b", "#10b981"];

/**
 * 후보 경로 카드 (2·3순위) — 지도 아래 가로로 배치.
 *
 * ⚠️ 클릭 · 지도에 미리보기 겹침 → `[이 경로로 변경]` 눌러야 상단 결정 자리와 스왑
 *    (§FRONTEND_SPEC v0.2 §5-2 시나리오 B).
 * ⚠️ 참고 점수(규칙 기반·확률 아님)는 크게 · 나머지 메타(ETA · 거리)는 부속.
 * ⚠️ **hover subtle elevation** (§design-lab guide 4.4 · motion motivated) —
 *    "이 카드는 클릭 가능하다" 는 어포던스 · 얕은 shadow + border 톤.
 * ⚠️ **focus-visible ring** — 키보드 내비게이션 (§CLAUDE.md a11y).
 */
export function CandidateCard({ candidate, previewing, onPreview, onPromote }: CandidateCardProps) {
  const score = referenceScore(candidate.passableProb);
  const etaMin = Math.floor(candidate.etaSec / 60);
  const etaSec = candidate.etaSec % 60;

  const impassable =
    candidate.passableForVehicle !== true || candidate.hasUnresolvedStaticNoGo === true;
  return (
    <div
      className={cn(
        "border-border bg-surface hover:border-border/80 flex min-w-0 flex-1 flex-col gap-2 rounded-md border p-3 transition-all hover:shadow-[var(--shadow-hover)]",
        previewing && "border-primary/50 bg-surface-2",
        impassable && "opacity-70",
      )}
    >
      <div className="flex items-start justify-between gap-2">
        <div className="flex items-center gap-1.5">
          <span
            aria-hidden
            className="inline-block h-2 w-2 rounded-full"
            style={{ backgroundColor: RANK_DOT_COLORS[candidate.rank - 1] ?? "#94a3b8" }}
          />
          <span className="bg-muted text-muted-foreground rounded px-1.5 py-0.5 text-[10.5px] font-medium">
            {candidate.rank}순위
          </span>
          <span className="text-foreground tabular text-[15px] font-semibold">
            {score}
            <span className="text-muted-foreground ml-0.5 text-[11px]">점</span>
          </span>
          {impassable && (
            <span className="bg-danger/15 text-danger rounded px-1.5 py-0.5 text-[10px] font-medium">
              차량 진입 불가
            </span>
          )}
        </div>
        <div className="text-muted-foreground tabular flex flex-col items-end text-[11px]">
          <span>
            ETA {etaMin}:{String(etaSec).padStart(2, "0")}
          </span>
          <span>{(candidate.distanceM / 1000).toFixed(2)} km</span>
        </div>
      </div>

      <p className="text-muted-foreground line-clamp-2 text-[11.5px] leading-snug">
        {candidate.explanation}
      </p>

      <div className="mt-auto flex items-center gap-1.5 pt-1">
        <button
          type="button"
          onClick={onPreview}
          className={cn(
            "focus-visible:ring-ring focus-visible:ring-offset-background flex-1 rounded px-2 py-1.5 text-[11px] font-medium transition-colors focus-visible:ring-2 focus-visible:ring-offset-2 focus-visible:outline-none",
            previewing
              ? "bg-muted text-foreground"
              : "text-muted-foreground hover:bg-muted hover:text-foreground",
          )}
        >
          {previewing ? "미리보기 중" : "지도에 미리보기"}
        </button>
        <button
          type="button"
          onClick={onPromote}
          disabled={!previewing || impassable}
          aria-disabled={!previewing || impassable}
          className={cn(
            "focus-visible:ring-ring focus-visible:ring-offset-background flex items-center gap-1 rounded px-2 py-1.5 text-[11px] font-medium transition-colors focus-visible:ring-2 focus-visible:ring-offset-2 focus-visible:outline-none",
            "bg-primary text-primary-foreground hover:bg-primary/90 disabled:cursor-not-allowed disabled:opacity-40",
          )}
        >
          변경
          <ArrowUpRight size={11} strokeWidth={2} />
        </button>
      </div>
    </div>
  );
}
