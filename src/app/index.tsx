import { Redirect } from 'expo-router';
import { useCallback, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  FlatList,
  Pressable,
  StyleSheet,
  Switch,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import Blocker, { type AppInfo } from '../../modules/blocker';
import { useOnActive } from '../hooks/useOnActive';
import { colors } from '../theme/colors';

function formatRemaining(ms: number) {
  const seconds = Math.ceil(ms / 1000);
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`;
}

export default function Home() {
  const [enabled, setEnabled] = useState(() => Blocker.isServiceEnabled());
  const [apps, setApps] = useState<AppInfo[] | null>(null);

  const refresh = useCallback(() => {
    setEnabled(Blocker.isServiceEnabled());
    Blocker.getApps().then(setApps, () => setApps([]));
  }, []);
  useOnActive(refresh);

  if (!enabled) return <Redirect href="/onboarding" />;

  function block(app: AppInfo) {
    if (!Blocker.blockApp(app.packageName)) return;
    setApps((list) =>
      list ? list.map((a) => (a.packageName === app.packageName ? { ...a, blocked: true } : a)) : list,
    );
  }

  function askToUnblock(app: AppInfo) {
    Alert.alert(
      `Unblock ${app.label}?`,
      'You will need to type 120 characters within 90 seconds. Leaving the challenge counts as a failed attempt and starts a 5-minute cooldown.',
      [
        { text: 'Cancel', style: 'cancel' },
        {
          text: 'Start challenge',
          onPress: async () => {
            const result = await Blocker.requestUnblock(app.packageName);
            if (!result.started) {
              Alert.alert('Cooldown', `Try again in ${formatRemaining(result.cooldownMs)}.`);
            }
            // On success the list refreshes when the app comes back to the foreground.
          },
        },
      ],
    );
  }

  const blockedCount = apps?.filter((a) => a.blocked).length ?? 0;

  return (
    <SafeAreaView style={styles.screen} edges={['top', 'left', 'right']}>
      {apps === null ? (
        <ActivityIndicator style={styles.loading} size="large" color={colors.accent} />
      ) : (
        <FlatList
          data={apps}
          keyExtractor={(app) => app.packageName}
          contentContainerStyle={styles.list}
          ListHeaderComponent={
            <View style={styles.header}>
              <Text style={styles.title}>Focus Blocker</Text>
              <Text style={styles.subtitle}>
                {blockedCount === 1 ? '1 app blocked' : `${blockedCount} apps blocked`}. Tap an app
                to block it. Unblocking needs the typing challenge.
              </Text>
            </View>
          }
          renderItem={({ item }) => (
            <Pressable
              accessibilityRole="switch"
              accessibilityState={{ checked: item.blocked }}
              onPress={() => (item.blocked ? askToUnblock(item) : block(item))}
              style={({ pressed }) => [styles.row, pressed && styles.pressed]}
            >
              <View style={styles.rowText}>
                <Text style={styles.label} numberOfLines={1}>
                  {item.label}
                </Text>
                <Text style={styles.packageName} numberOfLines={1}>
                  {item.packageName}
                </Text>
              </View>
              {/* The whole row handles the tap; the switch only shows the state. */}
              <View pointerEvents="none">
                <Switch
                  value={item.blocked}
                  trackColor={{ false: colors.background, true: colors.accent }}
                  thumbColor={item.blocked ? colors.onAccent : colors.textSecondary}
                />
              </View>
            </Pressable>
          )}
        />
      )}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    backgroundColor: colors.background,
  },
  loading: {
    flex: 1,
  },
  list: {
    padding: 24,
    paddingBottom: 48,
    gap: 10,
  },
  header: {
    gap: 8,
    marginTop: 24,
    marginBottom: 14,
  },
  title: {
    color: colors.text,
    fontSize: 30,
    fontWeight: '700',
  },
  subtitle: {
    color: colors.textSecondary,
    fontSize: 16,
    lineHeight: 24,
  },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 16,
    minHeight: 72,
    paddingHorizontal: 20,
    paddingVertical: 12,
    borderRadius: 14,
    backgroundColor: colors.surface,
  },
  pressed: {
    opacity: 0.8,
  },
  rowText: {
    flex: 1,
    gap: 2,
  },
  label: {
    color: colors.text,
    fontSize: 17,
    fontWeight: '600',
  },
  packageName: {
    color: colors.textSecondary,
    fontSize: 13,
  },
});
