import { useCallback, useEffect, useState } from 'react';

export function useCountdown(initialSeconds = 0) {
  const [secondsLeft, setSecondsLeft] = useState(Math.max(0, Number(initialSeconds) || 0));

  useEffect(() => {
    if (secondsLeft <= 0) return undefined;
    const id = setTimeout(() => {
      setSecondsLeft((prev) => Math.max(0, prev - 1));
    }, 1000);
    return () => clearTimeout(id);
  }, [secondsLeft]);

  const restart = useCallback((nextSeconds = 60) => {
    setSecondsLeft(Math.max(0, Number(nextSeconds) || 0));
  }, []);

  return {
    secondsLeft,
    isActive: secondsLeft > 0,
    restart,
  };
}
