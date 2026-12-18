import { useState } from 'react';
import { Smartphone, X } from 'lucide-react';
import { usePWAInstall } from '../hooks/usePWAInstall';

export function PWAInstallButton({ compact = false }: { compact?: boolean }) {
  const { isInstallable, isInstalled, isIOS, install } = usePWAInstall();
  const [showGuide, setShowGuide] = useState(false);

  if (isInstalled) return null;

  const handleClick = async () => {
    if (isInstallable) {
      await install();
      return;
    }
    setShowGuide(true);
  };

  return (
    <>
      <button
        type="button"
        onClick={handleClick}
        className={
          compact
            ? 'inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold border border-[#B6FF2E]/70 text-[#B6FF2E] hover:bg-[#B6FF2E]/10 transition-colors whitespace-nowrap shrink-0 cursor-pointer'
            : 'inline-flex items-center gap-2 px-4 py-2 text-xs font-semibold border border-[#232934] text-[#F1F3F5] hover:border-[#B6FF2E] hover:text-[#B6FF2E] transition-colors whitespace-nowrap shrink-0 cursor-pointer'
        }
      >
        <Smartphone className="w-3.5 h-3.5" />
        Install App
      </button>

      {showGuide && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4"
          role="dialog"
          aria-modal="true"
          aria-label="Install Extreme Game Booster App"
        >
          <div className="w-full max-w-sm border border-[#232934] bg-[#0B0D10] p-6 space-y-4">
            <div className="flex items-start justify-between gap-3">
              <h3 className="font-display text-2xl font-bold text-[#F1F3F5]">
                Install as Phone App
              </h3>
              <button
                type="button"
                onClick={() => setShowGuide(false)}
                aria-label="Close install guide"
                className="p-1 text-[#94A0B0] hover:text-[#F1F3F5] cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            {isIOS ? (
              <p className="text-sm text-[#CBD5E1] leading-relaxed">
                1. Tap the <span className="text-[#F1F3F5] font-semibold">Share</span> icon in Safari.<br />
                2. Tap <span className="text-[#F1F3F5] font-semibold">Add to Home Screen</span>.<br />
                3. Launch fullscreen directly from your home screen.
              </p>
            ) : (
              <p className="text-sm text-[#CBD5E1] leading-relaxed">
                1. Open the browser menu (<span className="text-[#F1F3F5] font-semibold">⋮</span>) in Chrome or Edge.<br />
                2. Tap <span className="text-[#F1F3F5] font-semibold">Add to Home screen</span> or <span className="text-[#F1F3F5] font-semibold">Install app</span>.<br />
                3. For the native Android APK with ADPF &amp; auto-game detection, open the <span className="text-[#B6FF2E] font-semibold">Build APK</span> tab.
              </p>
            )}
            <button
              type="button"
              onClick={() => setShowGuide(false)}
              className="w-full py-2.5 text-xs font-semibold bg-[#B6FF2E] text-[#050608] hover:bg-[#c8ff5c] transition-colors cursor-pointer"
            >
              Got it
            </button>
          </div>
        </div>
      )}
    </>
  );
}
