import { useCallback, useEffect, useMemo, useState } from 'react';
import { Download, Gauge, Gamepad2, Wrench, WifiOff } from 'lucide-react';
import { useBrowserTelemetry } from './hooks/useBrowserTelemetry';
import { useWakeLock } from './hooks/useWakeLock';
import { useOnlineStatus } from './hooks/useOnlineStatus';
import { GamesTab, type GameProfileEntry, type GameProfileMode } from './components/GamesTab';
import { ToolsTab } from './components/ToolsTab';
import { PWAInstallButton } from './components/PWAInstallButton';

type AppTab = 'boost' | 'games' | 'tools';

const POWER_MODES: { id: GameProfileMode; label: string; hz: number }[] = [
  { id: 'balanced', label: 'Balanced', hz: 60 },
  { id: 'pro', label: 'Pro', hz: 90 },
  { id: 'max_safe', label: 'Max Safe', hz: 120 },
];

function formatDuration(sec: number): string {
  const m = Math.floor(sec / 60);
  const s = sec % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

export default function App() {
  const telemetry = useBrowserTelemetry();
  const wakeLock = useWakeLock();
  const isOnline = useOnlineStatus();

  const [tab, setTab] = useState<AppTab>('boost');
  const [powerMode, setPowerMode] = useState<GameProfileMode>('max_safe');
  const [boostActive, setBoostActive] = useState(false);
  const [bgGuard, setBgGuard] = useState(false);
  const [sessionSec, setSessionSec] = useState(0);
  const [activeGameLabel, setActiveGameLabel] = useState<string | null>(null);
  const [livePingMs, setLivePingMs] = useState<number | null>(null);
  const [fpsHistory, setFpsHistory] = useState<number[]>([]);
  const [notifStatus, setNotifStatus] = useState<string | null>(null);

  // Record real FPS samples for live sparkline + 1% Low calculation
  useEffect(() => {
    if (telemetry.fps !== null && telemetry.fps > 0) {
      setFpsHistory((prev) => [...prev.slice(-39), telemetry.fps!]);
    }
  }, [telemetry.fps, telemetry.measuredAt]);

  const onePercentLow = useMemo(() => {
    if (fpsHistory.length < 5) return null;
    const sorted = [...fpsHistory].sort((a, b) => a - b);
    return sorted[0];
  }, [fpsHistory]);

  // Active session timer while Boost or Background Guard is ON
  useEffect(() => {
    if (!boostActive && !bgGuard) {
      setSessionSec(0);
      return;
    }
    const id = window.setInterval(() => setSessionSec((s) => s + 1), 1000);
    return () => window.clearInterval(id);
  }, [boostActive, bgGuard]);

  // Auto re-acquire real Screen Wake Lock when returning to the app
  useEffect(() => {
    const onVisible = () => {
      if (document.visibilityState === 'visible' && (boostActive || bgGuard) && wakeLock.supported) {
        void wakeLock.request();
      }
    };
    document.addEventListener('visibilitychange', onVisible);
    return () => document.removeEventListener('visibilitychange', onVisible);
  }, [boostActive, bgGuard, wakeLock]);

  const measurePing = useCallback(async () => {
    try {
      const start = performance.now();
      const res = await fetch(`/api/ping?b=${Date.now()}`, { cache: 'no-store' });
      if (res.ok) setLivePingMs(Math.round(performance.now() - start));
    } catch {
      setLivePingMs(null);
    }
  }, []);

  const postSessionNotification = useCallback(async (title: string, body: string) => {
    if (typeof Notification === 'undefined') return;
    try {
      let perm = Notification.permission;
      if (perm === 'default') {
        perm = await Notification.requestPermission();
      }
      if (perm === 'granted') {
        setNotifStatus('Active');
        if ('serviceWorker' in navigator) {
          const reg = await navigator.serviceWorker.getRegistration();
          if (reg) {
            await reg.showNotification(title, {
              body,
              icon: '/pwa-192x192.png',
              tag: 'egb-background-guard',
              silent: true,
            });
            return;
          }
        }
        new Notification(title, { body, icon: '/pwa-192x192.png', silent: true });
      } else {
        setNotifStatus('Blocked');
      }
    } catch {
      setNotifStatus(null);
    }
  }, []);

  const handleToggleBoost = async () => {
    if (boostActive) {
      setBoostActive(false);
      setActiveGameLabel(null);
      if (!bgGuard) await wakeLock.release();
      return;
    }
    setBoostActive(true);
    if (wakeLock.supported) await wakeLock.request();
    void measurePing();
  };

  const handleToggleBgGuard = async () => {
    if (bgGuard) {
      setBgGuard(false);
      setNotifStatus(null);
      if (!boostActive) await wakeLock.release();
      return;
    }
    setBgGuard(true);
    if (wakeLock.supported) await wakeLock.request();
    void measurePing();
    void postSessionNotification(
      'EXTREME GAME BOOSTER',
      `Background Guard ON · ${POWER_MODES.find((m) => m.id === powerMode)?.label ?? 'Max Safe'} mode`
    );
  };

  const handleApplyGameProfile = (game: GameProfileEntry) => {
    setPowerMode(game.mode);
    setActiveGameLabel(game.name);
    setBoostActive(true);
    setTab('boost');
    if (wakeLock.supported) void wakeLock.request();
    void measurePing();
  };

  const currentMode = POWER_MODES.find((m) => m.id === powerMode) ?? POWER_MODES[2];

  const navItems: { id: AppTab; label: string; Icon: typeof Gauge }[] = [
    { id: 'boost', label: 'Boost', Icon: Gauge },
    { id: 'games', label: 'Games', Icon: Gamepad2 },
    { id: 'tools', label: 'Tools', Icon: Wrench },
  ];

  return (
    <div className="min-h-screen bg-[#050608] text-[#F1F3F5] flex flex-col pb-16 md:pb-0">
      {/* Minimal 3-zone header */}
      <header className="sticky top-0 z-40 bg-[#050608]/95 backdrop-blur border-b border-[#1A1F27]">
        <div className="max-w-[960px] mx-auto px-4 md:px-6 h-14 flex items-center justify-between gap-8">
          <button
            type="button"
            onClick={() => setTab('boost')}
            className="font-display text-lg font-bold tracking-wider text-[#F1F3F5] whitespace-nowrap shrink-0 cursor-pointer"
          >
            EXTREME GAME BOOSTER
          </button>

          <nav className="hidden md:flex items-center gap-6 text-sm font-medium text-[#94A0B0]">
            {navItems.map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={() => setTab(item.id)}
                className={`whitespace-nowrap shrink-0 cursor-pointer transition-colors pb-0.5 border-b-2 ${
                  tab === item.id
                    ? 'text-[#F1F3F5] border-[#B6FF2E]'
                    : 'text-[#94A0B0] border-transparent hover:text-[#F1F3F5]'
                }`}
              >
                {item.label}
              </button>
            ))}
          </nav>

          <a
            href="/api/download-source-zip"
            className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold bg-[#B6FF2E] text-[#050608] hover:bg-[#c8ff5c] transition-colors whitespace-nowrap shrink-0"
          >
            <Download className="w-3.5 h-3.5" />
            APK ZIP
          </a>
        </div>
      </header>

      <main className="flex-1 max-w-[960px] w-full mx-auto px-4 md:px-6 py-7 md:py-10">
        {tab === 'boost' && (
          <div className="max-w-xl mx-auto space-y-6">
            {/* Power Mode Selector */}
            <div className="grid grid-cols-3 gap-1.5 p-1 bg-[#0B0D10] border border-[#1E232C]">
              {POWER_MODES.map((m) => (
                <button
                  key={m.id}
                  type="button"
                  onClick={() => setPowerMode(m.id)}
                  className={`py-2.5 text-xs font-semibold cursor-pointer transition-colors whitespace-nowrap ${
                    powerMode === m.id
                      ? 'bg-[#B6FF2E] text-[#050608]'
                      : 'text-[#94A0B0] hover:text-[#F1F3F5]'
                  }`}
                >
                  {m.label}
                </button>
              ))}
            </div>

            {/* Central One-Tap Power Orb */}
            <div className="border border-[#1E232C] bg-[#0B0D10] py-10 px-6 flex flex-col items-center gap-6">
              {activeGameLabel && (
                <div className="font-mono-tabular text-xs text-[#B6FF2E]">
                  {activeGameLabel}
                </div>
              )}

              <button
                type="button"
                onClick={handleToggleBoost}
                aria-label={boostActive ? 'Turn off Extreme Boost' : 'Turn on Extreme Boost'}
                className="relative w-52 h-52 rounded-full bg-[#050608] flex flex-col items-center justify-center cursor-pointer transition-transform active:scale-[0.97] focus-visible:outline-2 focus-visible:outline-[#B6FF2E]"
              >
                <svg className="w-full h-full absolute inset-0" viewBox="0 0 180 180" aria-hidden="true">
                  <circle cx="90" cy="90" r="82" fill="none" stroke="#1E232C" strokeWidth="4" />
                  <circle
                    cx="90"
                    cy="90"
                    r="82"
                    fill="none"
                    stroke={boostActive ? '#B6FF2E' : '#3A4352'}
                    strokeWidth="6"
                    strokeLinecap="round"
                    strokeDasharray={boostActive ? '515 0' : '260 255'}
                    transform="rotate(-90 90 90)"
                  />
                </svg>
                <span className={`font-mono-tabular text-[11px] tracking-widest ${boostActive ? 'text-[#B6FF2E]' : 'text-[#94A0B0]'}`}>
                  {boostActive ? `RUNNING · ${formatDuration(sessionSec)}` : 'TAP TO START'}
                </span>
                <span className="font-display text-4xl font-bold tracking-wide text-[#F1F3F5] mt-1">
                  {boostActive ? 'BOOST ON' : 'BOOST'}
                </span>
                <span className="font-mono-tabular text-[11px] text-[#94A0B0] mt-1">
                  {currentMode.hz} Hz · {wakeLock.active ? 'Awake' : 'Standby'}
                </span>
              </button>

              {/* Background Guard Toggle */}
              <button
                type="button"
                onClick={handleToggleBgGuard}
                className="w-full max-w-sm border border-[#1E232C] bg-[#050608] px-4 py-3.5 flex items-center justify-between gap-4 cursor-pointer hover:border-[#B6FF2E]/50 transition-colors"
              >
                <div className="text-left">
                  <div className="text-sm font-semibold text-[#F1F3F5]">Background Guard</div>
                  <div className="font-mono-tabular text-[11px] text-[#94A0B0]">
                    {bgGuard
                      ? `Active${notifStatus === 'Active' ? ' · Notification On' : ''} · Auto Wake Lock`
                      : 'Keep session awake & notify in background'}
                  </div>
                </div>
                <span
                  className={`w-11 h-6 rounded-full p-0.5 transition-colors shrink-0 flex items-center ${
                    bgGuard ? 'bg-[#B6FF2E] justify-end' : 'bg-[#252B36] justify-start'
                  }`}
                >
                  <span className={`w-5 h-5 rounded-full ${bgGuard ? 'bg-[#050608]' : 'bg-[#94A0B0]'}`} />
                </span>
              </button>
            </div>

            {/* 4 Clean Live Metrics */}
            <div className="grid grid-cols-4 border border-[#1E232C] bg-[#0B0D10] divide-x divide-[#1E232C] text-center">
              <div className="py-4 px-2">
                <div className="text-[10px] text-[#94A0B0]">FPS</div>
                <div className="font-mono-tabular text-lg font-semibold text-[#B6FF2E]">
                  {telemetry.fps ?? '—'}
                </div>
              </div>
              <div className="py-4 px-2">
                <div className="text-[10px] text-[#94A0B0]">1% LOW</div>
                <div className="font-mono-tabular text-lg font-semibold text-[#F1F3F5]">
                  {onePercentLow ?? '—'}
                </div>
              </div>
              <div className="py-4 px-2">
                <div className="text-[10px] text-[#94A0B0]">FRAME</div>
                <div className="font-mono-tabular text-lg font-semibold text-[#F1F3F5]">
                  {telemetry.frameTimeMs !== null ? `${telemetry.frameTimeMs}` : '—'}
                </div>
              </div>
              <div className="py-4 px-2">
                <div className="text-[10px] text-[#94A0B0]">PING</div>
                <div className="font-mono-tabular text-lg font-semibold text-[#F1F3F5]">
                  {livePingMs !== null ? `${livePingMs}` : '—'}
                </div>
              </div>
            </div>

            {/* Quiet install row */}
            <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
              <span className="text-[11px] text-[#64748B]">
                Thermal protection active · For full OS foreground service use APK ZIP
              </span>
              <PWAInstallButton compact />
            </div>
          </div>
        )}

        {tab === 'games' && <GamesTab onApplyProfile={handleApplyGameProfile} />}
        {tab === 'tools' && (
          <ToolsTab
            telemetry={telemetry}
            fpsHistory={fpsHistory}
            onePercentLow={onePercentLow}
          />
        )}
      </main>

      {!isOnline && (
        <div className="fixed bottom-20 md:bottom-4 left-4 z-50 flex items-center gap-2 bg-[#F59E0B] text-[#050608] px-3 py-1.5 text-xs font-semibold">
          <WifiOff className="w-3.5 h-3.5" />
          Offline — Cached app ready
        </div>
      )}

      {/* Simple 3-tab mobile bottom bar */}
      <nav
        aria-label="App navigation"
        className="md:hidden fixed bottom-0 left-0 right-0 z-40 h-16 bg-[#080A0D]/95 backdrop-blur border-t border-[#1E232C] grid grid-cols-3"
      >
        {navItems.map(({ id, label, Icon }) => {
          const active = tab === id;
          return (
            <button
              key={id}
              type="button"
              onClick={() => setTab(id)}
              className="flex flex-col items-center justify-center gap-1 min-h-[44px] cursor-pointer"
            >
              <Icon className={`w-5 h-5 ${active ? 'text-[#B6FF2E]' : 'text-[#94A0B0]'}`} />
              <span className={`text-[10px] font-medium ${active ? 'text-[#B6FF2E]' : 'text-[#94A0B0]'}`}>
                {label}
              </span>
            </button>
          );
        })}
      </nav>
    </div>
  );
}
