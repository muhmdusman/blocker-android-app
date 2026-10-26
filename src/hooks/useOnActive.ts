import { useFocusEffect } from 'expo-router';
import { useCallback } from 'react';
import { AppState } from 'react-native';

/**
 * Runs the callback when the screen gets focus (including switching tabs) and every time the
 * app comes back to the foreground while it is focused, for example after returning from
 * Settings or from the challenge screen. Pass a stable function (useCallback).
 */
export function useOnActive(callback: () => void) {
  useFocusEffect(
    useCallback(() => {
      callback();
      const subscription = AppState.addEventListener('change', (state) => {
        if (state === 'active') callback();
      });
      return () => subscription.remove();
    }, [callback]),
  );
}
