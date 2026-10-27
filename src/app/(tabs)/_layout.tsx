import { Redirect } from 'expo-router';
import { Tabs } from 'expo-router/js-tabs';
import { useCallback, useState } from 'react';
import { StyleSheet, View } from 'react-native';

import Blocker from '../../../modules/blocker';
import { useOnActive } from '../../hooks/useOnActive';
import { colors } from '../../theme/colors';

// A short bar above the label of the selected tab. There is no icon library on purpose.
function Indicator({ focused }: { focused: boolean }) {
  return <View style={[styles.indicator, focused && styles.indicatorOn]} />;
}

export default function TabsLayout() {
  const [enabled, setEnabled] = useState(() => Blocker.isServiceEnabled());
  useOnActive(useCallback(() => setEnabled(Blocker.isServiceEnabled()), []));

  if (!enabled) return <Redirect href="/onboarding" />;

  return (
    <Tabs
      screenOptions={{
        headerShown: false,
        sceneStyle: { backgroundColor: colors.background },
        tabBarStyle: styles.bar,
        tabBarActiveTintColor: colors.accent,
        tabBarInactiveTintColor: colors.textSecondary,
        tabBarLabelStyle: styles.label,
        tabBarIcon: ({ focused }) => <Indicator focused={focused} />,
      }}
    >
      <Tabs.Screen name="index" options={{ title: 'Blocking' }} />
      <Tabs.Screen name="blocklist" options={{ title: 'Blocklist' }} />
      <Tabs.Screen name="settings" options={{ title: 'Settings' }} />
    </Tabs>
  );
}

const styles = StyleSheet.create({
  bar: {
    height: 72,
    paddingTop: 8,
    backgroundColor: colors.surface,
    borderTopWidth: 0,
  },
  label: {
    fontSize: 14,
    fontWeight: '700',
    marginBottom: 6,
  },
  indicator: {
    width: 32,
    height: 4,
    borderRadius: 2,
  },
  indicatorOn: {
    backgroundColor: colors.accent,
  },
});
