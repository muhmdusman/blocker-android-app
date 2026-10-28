import { router } from 'expo-router';
import { useCallback, useState } from 'react';
import { Linking, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import Blocker from '../../modules/blocker';
import { Button } from '../components/Button';
import { useOnActive } from '../hooks/useOnActive';
import { colors } from '../theme/colors';

export default function Onboarding() {
  const [enabled, setEnabled] = useState(false);
  useOnActive(useCallback(() => setEnabled(Blocker.isServiceEnabled()), []));

  return (
    <SafeAreaView style={styles.screen}>
      <ScrollView contentContainerStyle={styles.content}>
        <Text style={styles.title}>Turn on Focus Blocker</Text>
        <Text style={styles.body}>
          Focus Blocker uses an accessibility service to notice when you open an app, site or
          keyword you blocked, and covers it with a block screen. It checks which app is open
          and reads only the address bar of supported browsers, Focus Blocker’s own
          uninstall and Settings pages, and the Private DNS setting while the adult filter is
          on. It does not store, log or send anything it reads.
        </Text>

        <View style={styles.status}>
          <View style={[styles.dot, { backgroundColor: enabled ? colors.accent : colors.error }]} />
          <Text style={styles.statusText}>
            {enabled ? 'The service is on' : 'The service is off'}
          </Text>
        </View>

        {enabled ? (
          <Button title="Continue" onPress={() => router.replace('/')} />
        ) : (
          <>
            <Button
              title="Open Accessibility settings"
              onPress={() => void Blocker.openAccessibilitySettings()}
            />
            <Text style={styles.hint}>
              In Settings, open Downloaded apps, then Focus Blocker, and turn on Use Focus
              Blocker.
            </Text>
            <Text style={styles.hint}>
              If the switch is greyed out, Android has restricted it because the app was not
              installed from a store. Open App info, tap the ⋮ menu, choose Allow restricted
              settings, then try again.
            </Text>
            <Button
              title="Open App info"
              variant="secondary"
              onPress={() => void Linking.openSettings()}
            />
          </>
        )}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    backgroundColor: colors.background,
  },
  content: {
    padding: 24,
    gap: 20,
  },
  title: {
    color: colors.text,
    fontSize: 30,
    fontWeight: '700',
    marginTop: 24,
  },
  body: {
    color: colors.textSecondary,
    fontSize: 17,
    lineHeight: 26,
  },
  status: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    minHeight: 64,
    paddingHorizontal: 20,
    borderRadius: 14,
    backgroundColor: colors.surface,
  },
  dot: {
    width: 12,
    height: 12,
    borderRadius: 6,
  },
  statusText: {
    color: colors.text,
    fontSize: 17,
    fontWeight: '600',
  },
  hint: {
    color: colors.textSecondary,
    fontSize: 15,
    lineHeight: 22,
  },
});
