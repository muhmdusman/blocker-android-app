import type { ReactElement } from 'react';
import { ActivityIndicator, FlatList, Pressable, StyleSheet, Switch, Text, View } from 'react-native';

import Blocker, { type AppInfo } from '../../modules/blocker';
import { colors } from '../theme/colors';
import { askToRemove } from '../utils/challenge';

type Props = {
  apps: AppInfo[] | null;
  header: ReactElement;
  onChange: (apps: AppInfo[]) => void;
};

/** Launchable apps. Tapping blocks at once; unblocking needs the challenge. */
export function AppList({ apps, header, onChange }: Props) {
  if (apps === null) {
    return (
      <View style={styles.list}>
        {header}
        <ActivityIndicator style={styles.loading} size="large" color={colors.accent} />
      </View>
    );
  }

  function block(app: AppInfo) {
    if (!apps || !Blocker.blockApp(app.packageName)) return;
    onChange(apps.map((a) => (a.packageName === app.packageName ? { ...a, blocked: true } : a)));
  }

  return (
    <FlatList
      data={apps}
      keyExtractor={(app) => app.packageName}
      contentContainerStyle={styles.list}
      ListHeaderComponent={header}
      renderItem={({ item }) => (
        <Pressable
          accessibilityRole="switch"
          accessibilityLabel={item.label}
          accessibilityState={{ checked: item.blocked }}
          onPress={() =>
            item.blocked
              ? askToRemove(item.label, () => Blocker.requestUnblock(item.packageName))
              : block(item)
          }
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
  );
}

const styles = StyleSheet.create({
  list: {
    padding: 24,
    paddingBottom: 48,
    gap: 10,
  },
  loading: {
    marginTop: 48,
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
