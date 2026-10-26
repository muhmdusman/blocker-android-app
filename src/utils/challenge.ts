import { Alert } from 'react-native';

import type { UnblockRequest } from '../../modules/blocker';

export function formatRemaining(ms: number) {
  const seconds = Math.ceil(ms / 1000);
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`;
}

/**
 * Asks before opening the typing challenge that removes a rule.
 * The screens refresh when the app comes back to the foreground after the challenge.
 */
export function askToRemove(
  name: string,
  start: () => Promise<UnblockRequest>,
  title = `Unblock ${name}?`,
) {
  Alert.alert(
    title,
    'You will need to type 120 characters within 90 seconds. Leaving the challenge counts as a failed attempt and starts a 5-minute cooldown.',
    [
      { text: 'Cancel', style: 'cancel' },
      {
        text: 'Start challenge',
        onPress: async () => {
          const result = await start();
          if (!result.started) {
            Alert.alert('Cooldown', `Try again in ${formatRemaining(result.cooldownMs)}.`);
          }
        },
      },
    ],
  );
}
