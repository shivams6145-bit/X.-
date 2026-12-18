import { useEffect, useState } from 'react';
import { Plus, Trash2, Play } from 'lucide-react';

export type GameProfileMode = 'balanced' | 'pro' | 'max_safe';

export interface GameProfileEntry {
  id: string;
  name: string;
  packageName: string;
  mode: GameProfileMode;
  targetHz: 60 | 90 | 120 | 144;
  dndEnabled: boolean;
  lowLatencyWifi: boolean;
  autoBoost: boolean;
}

const STORAGE_KEY = 'egb_game_profiles_v1';

interface GamesTabProps {
  onApplyProfile: (game: GameProfileEntry) => void;
}

const MODE_LABELS: Record<GameProfileMode, string> = {
  balanced: 'Balanced',
  pro: 'Pro Turbo',
  max_safe: 'Max Safe',
};

export function GamesTab({ onApplyProfile }: GamesTabProps) {
  const [games, setGames] = useState<GameProfileEntry[]>(() => {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      return raw ? (JSON.parse(raw) as GameProfileEntry[]) : [];
    } catch {
      return [];
    }
  });
  const [showAdd, setShowAdd] = useState(false);
  const [name, setName] = useState('');
  const [pkg, setPkg] = useState('');
  const [mode, setMode] = useState<GameProfileMode>('max_safe');
  const [targetHz, setTargetHz] = useState<60 | 90 | 120 | 144>(120);
  const [activeId, setActiveId] = useState<string | null>(null);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(games));
    } catch {
      // Ignore storage quota errors
    }
  }, [games]);

  const handleAdd = (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = name.trim();
    if (!trimmed) return;
    const entry: GameProfileEntry = {
      id: `${Date.now()}`,
      name: trimmed,
      packageName: pkg.trim() || 'custom.android.game',
      mode,
      targetHz,
      dndEnabled: true,
      lowLatencyWifi: true,
      autoBoost: true,
    };
    setGames((prev) => [entry, ...prev]);
    setName('');
    setPkg('');
    setShowAdd(false);
  };

  const updateGame = (id: string, patch: Partial<GameProfileEntry>) => {
    setGames((prev) => prev.map((g) => (g.id === id ? { ...g, ...patch } : g)));
  };

  const removeGame = (id: string) => {
    setGames((prev) => prev.filter((g) => g.id !== id));
    if (activeId === id) setActiveId(null);
  };

  const handleBoostGame = (game: GameProfileEntry) => {
    setActiveId(game.id);
    onApplyProfile(game);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="space-y-1">
          <h1 className="font-display text-3xl sm:text-4xl font-bold tracking-tight text-[#F1F3F5]">
            Game Profiles
          </h1>
          <p className="text-xs text-[#94A0B0]">
            Assign custom refresh targets, DND, Wi-Fi lock, and power modes per game. Saved locally on this device.
          </p>
        </div>
        <button
          type="button"
          onClick={() => setShowAdd((v) => !v)}
          className="inline-flex items-center justify-center gap-2 px-4 py-2 text-xs font-semibold bg-[#B6FF2E] text-[#050608] hover:bg-[#c8ff5c] transition-colors cursor-pointer whitespace-nowrap shrink-0"
        >
          <Plus className="w-4 h-4" />
          {showAdd ? 'Cancel' : 'Add Game'}
        </button>
      </div>

      {showAdd && (
        <form
          onSubmit={handleAdd}
          className="border border-[#1E232C] bg-[#0B0D10] p-5 space-y-4"
        >
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <label className="space-y-1.5 block">
              <span className="text-xs text-[#94A0B0]">Game Name</span>
              <input
                type="text"
                required
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="e.g. Call of Duty Mobile"
                className="w-full px-3 py-2 text-sm bg-[#050608] border border-[#232934] text-[#F1F3F5] placeholder:text-[#64748B] focus:outline-none focus:border-[#B6FF2E]"
              />
            </label>
            <label className="space-y-1.5 block">
              <span className="text-xs text-[#94A0B0]">Android Package Name (optional)</span>
              <input
                type="text"
                value={pkg}
                onChange={(e) => setPkg(e.target.value)}
                placeholder="e.g. com.activision.callofduty.shooter"
                className="w-full px-3 py-2 text-sm font-mono-tabular bg-[#050608] border border-[#232934] text-[#F1F3F5] placeholder:text-[#64748B] focus:outline-none focus:border-[#B6FF2E]"
              />
            </label>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <label className="space-y-1.5 block">
              <span className="text-xs text-[#94A0B0]">Performance Profile</span>
              <select
                value={mode}
                onChange={(e) => setMode(e.target.value as GameProfileMode)}
                className="w-full px-3 py-2 text-sm bg-[#050608] border border-[#232934] text-[#F1F3F5] focus:outline-none focus:border-[#B6FF2E]"
              >
                <option value="balanced">Balanced (60 Hz focus)</option>
                <option value="pro">Pro Turbo (ADPF + Wi-Fi lock)</option>
                <option value="max_safe">Max Safe (Peak Hz + Wake Lock + Trim)</option>
              </select>
            </label>
            <label className="space-y-1.5 block">
              <span className="text-xs text-[#94A0B0]">Target Display Refresh Rate</span>
              <select
                value={targetHz}
                onChange={(e) => setTargetHz(Number(e.target.value) as 60 | 90 | 120 | 144)}
                className="w-full px-3 py-2 text-sm font-mono-tabular bg-[#050608] border border-[#232934] text-[#F1F3F5] focus:outline-none focus:border-[#B6FF2E]"
              >
                <option value={60}>60 Hz</option>
                <option value={90}>90 Hz</option>
                <option value={120}>120 Hz</option>
                <option value={144}>144 Hz</option>
              </select>
            </label>
          </div>
          <div className="flex justify-end">
            <button
              type="submit"
              className="px-5 py-2 text-xs font-semibold bg-[#B6FF2E] text-[#050608] hover:bg-[#c8ff5c] transition-colors cursor-pointer"
            >
              Save Profile
            </button>
          </div>
        </form>
      )}

      {games.length === 0 ? (
        <div className="border border-[#1E232C] bg-[#0B0D10] p-8 space-y-3">
          <h2 className="text-base font-semibold text-[#F1F3F5]">No game profiles saved yet</h2>
          <p className="text-sm text-[#94A0B0] max-w-xl leading-relaxed">
            In the native Android APK, installed games tagged <span className="font-mono-tabular text-[#CBD5E1]">CATEGORY_GAME</span> are auto-detected via <span className="font-mono-tabular text-[#CBD5E1]">PackageManager</span>. Add your games here to configure per-game performance profiles right now.
          </p>
          <button
            type="button"
            onClick={() => setShowAdd(true)}
            className="inline-flex items-center gap-2 px-4 py-2 text-xs font-semibold border border-[#B6FF2E] text-[#B6FF2E] hover:bg-[#B6FF2E]/10 transition-colors cursor-pointer"
          >
            <Plus className="w-3.5 h-3.5" />
            Add First Game
          </button>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {games.map((game) => {
            const isActive = activeId === game.id;
            return (
              <div
                key={game.id}
                className={`border bg-[#0B0D10] p-5 space-y-4 ${
                  isActive ? 'border-[#B6FF2E]' : 'border-[#1E232C]'
                }`}
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="min-w-0">
                    <h3 className="text-base font-semibold text-[#F1F3F5] truncate">{game.name}</h3>
                    <p className="font-mono-tabular text-[11px] text-[#64748B] truncate">
                      {game.packageName}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => removeGame(game.id)}
                    aria-label={`Remove ${game.name}`}
                    className="p-1.5 text-[#64748B] hover:text-[#EF4444] transition-colors cursor-pointer shrink-0"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>

                <div className="flex items-center gap-2 font-mono-tabular text-xs text-[#CBD5E1]">
                  <span>{MODE_LABELS[game.mode]}</span>
                  <span aria-hidden="true">·</span>
                  <span>{game.targetHz} Hz</span>
                  <span aria-hidden="true">·</span>
                  <span>{game.dndEnabled ? 'DND On' : 'DND Off'}</span>
                </div>

                <div className="grid grid-cols-3 gap-1.5 p-1 bg-[#050608] border border-[#1E232C]">
                  {(['balanced', 'pro', 'max_safe'] as GameProfileMode[]).map((m) => (
                    <button
                      key={m}
                      type="button"
                      onClick={() => updateGame(game.id, { mode: m })}
                      className={`py-1.5 text-[11px] font-medium cursor-pointer transition-colors ${
                        game.mode === m
                          ? 'bg-[#B6FF2E] text-[#050608]'
                          : 'text-[#94A0B0] hover:text-[#F1F3F5]'
                      }`}
                    >
                      {MODE_LABELS[m]}
                    </button>
                  ))}
                </div>

                <div className="flex items-center justify-between gap-2 pt-1">
                  <div className="flex items-center gap-3 text-xs text-[#94A0B0]">
                    <label className="inline-flex items-center gap-1.5 cursor-pointer">
                      <input
                        type="checkbox"
                        checked={game.dndEnabled}
                        onChange={(e) => updateGame(game.id, { dndEnabled: e.target.checked })}
                        className="accent-[#B6FF2E]"
                      />
                      DND
                    </label>
                    <label className="inline-flex items-center gap-1.5 cursor-pointer">
                      <input
                        type="checkbox"
                        checked={game.lowLatencyWifi}
                        onChange={(e) => updateGame(game.id, { lowLatencyWifi: e.target.checked })}
                        className="accent-[#B6FF2E]"
                      />
                      Wi-Fi Lock
                    </label>
                  </div>
                  <button
                    type="button"
                    onClick={() => handleBoostGame(game)}
                    className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold bg-[#B6FF2E] text-[#050608] hover:bg-[#c8ff5c] transition-colors cursor-pointer whitespace-nowrap"
                  >
                    <Play className="w-3.5 h-3.5" />
                    {isActive ? 'Applied' : 'Apply Boost'}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
