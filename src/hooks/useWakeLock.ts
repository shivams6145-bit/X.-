import { useCallback, useEffect, useRef, useState } from 'react';

export function useWakeLock() {
  const sentinelRef = useRef<WakeLockSentinel | null>(null);
  const [active, setActive] = useState(false);
  const [supported] = useState<boolean>(
    typeof navigator !== 'undefined' && 'wakeLock' in navigator
  );

  const release = useCallback(async () => {
    if (sentinelRef.current && !sentinelRef.current.released) {
      await sentinelRef.current.release().catch(() => {});
    }
    sentinelRef.current = null;
    setActive(false);
  }, []);

  const request = useCallback(async (): Promise<boolean> => {
    if (typeof navigator === 'undefined' || !('wakeLock' in navigator)) return false;
    try {
      const sentinel = await navigator.wakeLock.request('screen');
      sentinelRef.current = sentinel;
      setActive(true);
      sentinel.addEventListener('release', () => {
        setActive(false);
      });
      return true;
    } catch {
      setActive(false);
      return false;
    }
  }, []);

  useEffect(() => {
    return () => {
      void release();
    };
  }, [release]);

  return { supported, active, request, release };
}
