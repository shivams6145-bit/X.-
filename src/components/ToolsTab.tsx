import { useEffect, useRef, useState } from 'react';
import { Activity, Download, Crosshair, Zap } from 'lucide-react';
import { PWAInstallButton } from './PWAInstallButton';
import type { BrowserTelemetry } from '../types';

type CrosshairStyle = 'cross' | 'dot' | 'tshape' | 'circle';

interface ToolsTabProps {
  telemetry: BrowserTelemetry;
  fpsHistory: number[];
  onePercentLow: number | null;
}

const CROSSHAIR_COLORS = ['#B6FF2E', '#FFFFFF', '#EF4444', '#38BDF8'];

export function ToolsTab({ telemetry, fpsHistory, onePercentLow }: ToolsTabProps) {
  // 1. Crosshair Studio
  const [chStyle, setChStyle] = useState<CrosshairStyle>('cross');
  const [chColor, setChColor] = useState('#B6FF2E');
  const [chSize, setChSize] = useState(14);
  const [chGap, setChGap] = useState(5);
  const [chThick, setChThick] = useState(2);

  // 2. Real Touch-to-Frame Latency Tester
  const [touchState, setTouchState] = useState<'idle' | 'waiting' | 'ready'>('idle');
  const [lastReactionMs, setLastReactionMs] = useState<number | null>(null);
  const [reactionSamples, setReactionSamples] = useState<number[]>([]);
  const [touchFrameDelayMs, setTouchFrameDelayMs] = useState<number | null>(null);
  const readyAtRef = useRef<number>(0);
  const timerRef = useRef<number | null>(null);

  // 3. Real Ping & Jitter Probe
  const [pinging, setPinging] = useState(false);
  const [pingStats, setPingStats] = useState<{
    avg: number | null;
    jitter: number | null;
    loss: number;
  } | null>(null);

  useEffect(() => {
    return () => {
      if (timerRef.current !== null) window.clearTimeout(timerRef.current);
    };
  }, []);

  const startTouchTest = () => {
    if (timerRef.current !== null) window.clearTimeout(timerRef.current);
    setTouchState('waiting');
    const delay = 1200 + Math.random() * 1800;
    timerRef.current = window.setTimeout(() => {
      readyAtRef.current = performance.now();
      setTouchState('ready');
    }, delay);
  };

  const handlePadTap = (e: React.PointerEvent<HTMLButtonElement>) => {
    const tapStart = performance.now();
    // Measure real input-event-to-next-paint latency
    requestAnimationFrame(() => {
      setTouchFrameDelayMs(Math.max(1, Math.round(performance.now() - tapStart)));
    });

    if (touchState === 'idle') {
      startTouchTest();
      return;
    }
    if (touchState === 'waiting') {
      if (timerRef.current !== null) window.clearTimeout(timerRef.current);
      setTouchState('idle');
      return;
    }
    if (touchState === 'ready') {
      const ms = Math.round(e.timeStamp ? performance.now() - readyAtRef.current : performance.now() - readyAtRef.current);
      setLastReactionMs(ms);
      setReactionSamples((prev) => [ms, ...prev].slice(0, 5));
      setTouchState('idle');
    }
  };

  const avgReaction =
    reactionSamples.length > 0
      ? Math.round(reactionSamples.reduce((a, b) => a + b, 0) / reactionSamples.length)
      : null;

  const runPingTest = async () => {
    if (pinging) return;
    setPinging(true);
    const samples: number[] = [];
    const attempts = 5;
    for (let i = 0; i < attempts; i++) {
      try {
        const s = performance.now();
        const r = await fetch(`/api/ping?t=${Date.now()}-${i}`, { cache: 'no-store' });
        if (r.ok) samples.push(Math.round(performance.now() - s));
      } catch {
        // Counted as packet loss
      }
    }
    const loss = Math.round(((attempts - samples.length) / attempts) * 100);
    const avg = samples.length ? Math.round(samples.reduce((a, b) => a + b, 0) / samples.length) : null;
    const jitter =
      samples.length >= 2 && avg !== null
        ? Math.round(Math.sqrt(samples.reduce((acc, v) => acc + (v - avg) ** 2, 0) / samples.length))
        : null;
    setPingStats({ avg, jitter, loss });
    setPinging(false);
  };

  // SVG Sparkline path for real FPS history
  const maxChartFps = Math.max(60, ...fpsHistory, telemetry.fps ?? 60);
  const sparkPoints = fpsHistory
    .map((v, i) => {
      const x = fpsHistory.length > 1 ? (i / (fpsHistory.length - 1)) * 280 : 280;
      const y = 64 - Math.min(60, (v / maxChartFps) * 58);
      return `${x.toFixed(1)},${y.toFixed(1)}`;
    })
    .join(' ');

  return (
    <div className="space-y-6">
      <div className="space-y-1">
        <h1 className="font-display text-3xl sm:text-4xl font-bold tracking-tight text-[#F1F3F5]">
          Pro Tools
        </h1>
        <p className="text-xs text-[#94A0B0]">
          Unique real-time gaming utilities — all live, zero fake stats.
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-5 items-stretch">
        {/* 1. Crosshair Studio */}
        <section className="border border-[#1E232C] bg-[#0B0D10] p-5 space-y-4 flex flex-col justify-between">
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-sm font-semibold text-[#F1F3F5] flex items-center gap-2">
              <Crosshair className="w-4 h-4 text-[#B6FF2E]" />
              Pro Crosshair Studio
            </h2>
            <span className="font-mono-tabular text-[11px] text-[#94A0B0] uppercase">{chStyle}</span>
          </div>

          <div className="h-36 bg-[#050608] border border-[#1E232C] flex items-center justify-center relative overflow-hidden">
            <svg width="100" height="100" viewBox="0 0 100 100" aria-label="Live crosshair preview">
              {chStyle === 'dot' && <circle cx="50" cy="50" r={chThick + 1} fill={chColor} />}
              {chStyle === 'circle' && (
                <>
                  <circle cx="50" cy="50" r={chSize} fill="none" stroke={chColor} strokeWidth={chThick} />
                  <circle cx="50" cy="50" r={1.8} fill={chColor} />
                </>
              )}
              {(chStyle === 'cross' || chStyle === 'tshape') && (
                <>
                  {chStyle === 'cross' && (
                    <line x1="50" y1={50 - chGap - chSize} x2="50" y2={50 - chGap} stroke={chColor} strokeWidth={chThick} strokeLinecap="round" />
                  )}
                  <line x1="50" y1={50 + chGap} x2="50" y2={50 + chGap + chSize} stroke={chColor} strokeWidth={chThick} strokeLinecap="round" />
                  <line x1={50 - chGap - chSize} y1="50" x2={50 - chGap} y2="50" stroke={chColor} strokeWidth={chThick} strokeLinecap="round" />
                  <line x1={50 + chGap} y1="50" x2={50 + chGap + chSize} y2="50" stroke={chColor} strokeWidth={chThick} strokeLinecap="round" />
                </>
              )}
            </svg>
          </div>

          <div className="space-y-3">
            <div className="grid grid-cols-4 gap-1.5">
              {(['cross', 'tshape', 'circle', 'dot'] as CrosshairStyle[]).map((s) => (
                <button
                  key={s}
                  type="button"
                  onClick={() => setChStyle(s)}
                  className={`py-1.5 text-[11px] font-medium capitalize border cursor-pointer transition-colors ${
                    chStyle === s
                      ? 'border-[#B6FF2E] bg-[#B6FF2E]/10 text-[#B6FF2E]'
                      : 'border-[#1E232C] text-[#94A0B0] hover:text-[#F1F3F5]'
                  }`}
                >
                  {s === 'tshape' ? 'T-Shape' : s}
                </button>
              ))}
            </div>

            <div className="flex items-center justify-between gap-3">
              <div className="flex items-center gap-2">
                {CROSSHAIR_COLORS.map((hex) => (
                  <button
                    key={hex}
                    type="button"
                    onClick={() => setChColor(hex)}
                    aria-label={`Select crosshair color ${hex}`}
                    className={`w-6 h-6 rounded-full cursor-pointer border-2 ${
                      chColor === hex ? 'border-white scale-110' : 'border-transparent'
                    }`}
                    style={{ backgroundColor: hex }}
                  />
                ))}
              </div>
              <div className="flex items-center gap-3 text-[11px] font-mono-tabular text-[#94A0B0]">
                <label className="flex items-center gap-1.5">
                  Size
                  <input type="range" min={6} max={24} value={chSize} onChange={(e) => setChSize(Number(e.target.value))} className="w-16 accent-[#B6FF2E]" />
                </label>
                <label className="flex items-center gap-1.5">
                  Gap
                  <input type="range" min={2} max={12} value={chGap} onChange={(e) => setChGap(Number(e.target.value))} className="w-14 accent-[#B6FF2E]" />
                </label>
              </div>
            </div>
          </div>
        </section>

        {/* 2. Touch Response & Reflex Tester */}
        <section className="border border-[#1E232C] bg-[#0B0D10] p-5 space-y-4 flex flex-col justify-between">
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-sm font-semibold text-[#F1F3F5] flex items-center gap-2">
              <Zap className="w-4 h-4 text-[#B6FF2E]" />
              Touch &amp; Reflex Latency
            </h2>
            <span className="font-mono-tabular text-[11px] text-[#94A0B0]">
              {touchFrameDelayMs !== null ? `Paint ${touchFrameDelayMs} ms` : 'Tap pad'}
            </span>
          </div>

          <button
            type="button"
            onPointerDown={handlePadTap}
            className={`h-36 w-full border flex flex-col items-center justify-center gap-1 cursor-pointer transition-colors ${
              touchState === 'ready'
                ? 'bg-[#B6FF2E] border-[#B6FF2E] text-[#050608]'
                : touchState === 'waiting'
                  ? 'bg-[#17120A] border-[#F59E0B] text-[#F59E0B]'
                  : 'bg-[#050608] border-[#1E232C] text-[#F1F3F5] hover:border-[#B6FF2E]/60'
            }`}
          >
            <span className="font-display text-3xl font-bold tracking-wide">
              {touchState === 'ready'
                ? 'TAP NOW'
                : touchState === 'waiting'
                  ? 'HOLD...'
                  : lastReactionMs !== null
                    ? `${lastReactionMs} ms`
                    : 'START TEST'}
            </span>
            <span className="font-mono-tabular text-[11px] opacity-80">
              {touchState === 'idle' ? 'Measures real touch reaction speed' : touchState === 'waiting' ? 'Wait for lime flash' : 'Tap immediately'}
            </span>
          </button>

          <div className="flex items-center justify-between font-mono-tabular text-xs text-[#94A0B0]">
            <span>Avg: {avgReaction !== null ? `${avgReaction} ms` : '—'}</span>
            <span>Runs: {reactionSamples.length}/5</span>
            <button
              type="button"
              onClick={() => {
                setReactionSamples([]);
                setLastReactionMs(null);
              }}
              className="text-[#CBD5E1] hover:text-[#B6FF2E] cursor-pointer"
            >
              Reset
            </button>
          </div>
        </section>

        {/* 3. Live FPS Stability Graph */}
        <section className="border border-[#1E232C] bg-[#0B0D10] p-5 space-y-4">
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-sm font-semibold text-[#F1F3F5]">Live FPS Stability</h2>
            <span className="font-mono-tabular text-xs text-[#B6FF2E]">
              {telemetry.fps !== null ? `${telemetry.fps} FPS` : '—'}
              {onePercentLow !== null ? ` · 1% Low ${onePercentLow}` : ''}
            </span>
          </div>
          <div className="border border-[#1E232C] bg-[#050608] p-2">
            <svg viewBox="0 0 280 68" className="w-full h-20" aria-label="Real-time FPS sparkline">
              <line x1="0" y1="34" x2="280" y2="34" stroke="#1A1F27" strokeDasharray="4 4" />
              {sparkPoints && (
                <polyline
                  fill="none"
                  stroke="#B6FF2E"
                  strokeWidth="2"
                  strokeLinejoin="round"
                  points={sparkPoints}
                />
              )}
            </svg>
          </div>
          <div className="flex items-center justify-between font-mono-tabular text-xs text-[#94A0B0]">
            <span>Frame: {telemetry.frameTimeMs !== null ? `${telemetry.frameTimeMs} ms` : '—'}</span>
            <span>Drops: {telemetry.droppedFrames}</span>
            <span>Cores: {telemetry.logicalCores ?? '—'}</span>
          </div>
        </section>

        {/* 4. Real Ping & Jitter + App Actions */}
        <section className="border border-[#1E232C] bg-[#0B0D10] p-5 space-y-4 flex flex-col justify-between">
          <div className="space-y-3">
            <div className="flex items-center justify-between gap-2">
              <h2 className="text-sm font-semibold text-[#F1F3F5] flex items-center gap-2">
                <Activity className="w-4 h-4 text-[#B6FF2E]" />
                Ping &amp; Jitter Check
              </h2>
              <button
                type="button"
                onClick={runPingTest}
                disabled={pinging}
                className="px-3 py-1 text-xs font-semibold bg-[#B6FF2E] text-[#050608] hover:bg-[#c8ff5c] cursor-pointer disabled:opacity-60"
              >
                {pinging ? 'Testing...' : 'Test Ping'}
              </button>
            </div>
            <div className="grid grid-cols-3 gap-2 font-mono-tabular">
              <div className="border border-[#1E232C] bg-[#050608] p-3">
                <div className="text-[10px] text-[#64748B]">AVG PING</div>
                <div className="text-base font-semibold text-[#B6FF2E]">
                  {pingStats?.avg != null ? `${pingStats.avg} ms` : '—'}
                </div>
              </div>
              <div className="border border-[#1E232C] bg-[#050608] p-3">
                <div className="text-[10px] text-[#64748B]">JITTER</div>
                <div className="text-base font-semibold text-[#F1F3F5]">
                  {pingStats?.jitter != null ? `${pingStats.jitter} ms` : '—'}
                </div>
              </div>
              <div className="border border-[#1E232C] bg-[#050608] p-3">
                <div className="text-[10px] text-[#64748B]">LOSS</div>
                <div className="text-base font-semibold text-[#F1F3F5]">
                  {pingStats ? `${pingStats.loss}%` : '—'}
                </div>
              </div>
            </div>
          </div>

          <div className="pt-3 border-t border-[#1A1F27] flex flex-wrap items-center gap-2.5">
            <PWAInstallButton compact />
            <a
              href="/api/download-source-zip"
              className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold bg-[#B6FF2E] text-[#050608] hover:bg-[#c8ff5c] transition-colors whitespace-nowrap"
            >
              <Download className="w-3.5 h-3.5" />
              Android APK Project ZIP
            </a>
          </div>
        </section>
      </div>
    </div>
  );
}
