import { useEffect } from 'react';
import { AppState } from 'react-native';

/**
 * Runs the callback now and every time the app comes back to the foreground,
 * for example after returning from Settings or from the challenge screen.
 * Pass a stable function (useCallback).
 */
export function useOnActive(callback: () => void) {
  useEffect(() => {
    callback();
    const subscription = AppState.addEventListener('change', (state) => {
      if (state === 'active') callback();
    });
    return () => subscription.remove();
  }, [callback]);
}
