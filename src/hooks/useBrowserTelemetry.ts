import { useEffect, useState } from 'react';
import type { BrowserTelemetry } from '../types';

interface NavigatorExtended extends Navigator {
  deviceMemory?: number;
  connection?: {
    effectiveType?: string;
    downlink?: number;
    rtt?: number;
    type?: string;
  };
}

function readStaticBrowserMetrics() {
  const nav = navigator as NavigatorExtended;
  const conn = nav.connection;
  return {
    logicalCores: typeof navigator.hardwareConcurrency === 'number' ? navigator.hardwareConcurrency : null,
    deviceMemoryGb: typeof nav.deviceMemory === 'number' ? nav.deviceMemory : null,
    connectionType: conn?.type ?? conn?.effectiveType ?? null,
    downlinkMbps: typeof conn?.downlink === 'number' && conn.downlink > 0 ? conn.downlink : null,
    rttMs: typeof conn?.rtt === 'number' && conn.rtt > 0 ? conn.rtt : null,
    viewport: `${window.innerWidth}×${window.innerHeight}`,
    dpr: Number(window.devicePixelRatio.toFixed(2)),
  };
}

export function useBrowserTelemetry(): BrowserTelemetry {
  const [telemetry, setTelemetry] = useState<BrowserTelemetry>(() => ({
    fps: null,
    frameTimeMs: null,
    droppedFrames: 0,
    ...readStaticBrowserMetrics(),
    measuredAt: new Date().toLocaleTimeString([], { hour12: false }),
  }));

  useEffect(() => {
    let rafId = 0;
    let lastTs = 0;
    let windowStart = 0;
    let frames = 0;
    let drops = 0;

    const tick = (now: number) => {
      if (lastTs !== 0) {
        const dt = now - lastTs;
        if (dt > 28) drops++;
        if (windowStart === 0) windowStart = now;
        frames++;
        const elapsed = now - windowStart;
        if (elapsed >= 1000) {
          const measuredFps = Math.round((frames * 1000) / elapsed);
          const avgFrame = Number((1000 / Math.max(measuredFps, 1)).toFixed(1));
          setTelemetry({
            fps: measuredFps,
            frameTimeMs: avgFrame,
            droppedFrames: drops,
            ...readStaticBrowserMetrics(),
            measuredAt: new Date().toLocaleTimeString([], { hour12: false }),
          });
          windowStart = now;
          frames = 0;
          drops = 0;
        }
      }
      lastTs = now;
      rafId = requestAnimationFrame(tick);
    };

    rafId = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(rafId);
  }, []);

  return telemetry;
}
