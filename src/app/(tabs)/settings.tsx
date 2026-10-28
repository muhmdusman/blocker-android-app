import Constants from 'expo-constants';
import { useCallback, useState } from 'react';
import { Linking, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import Blocker from '../../../modules/blocker';
import { Button } from '../../components/Button';
import { Card, Section, StatusDot, text } from '../../components/Card';
import { useOnActive } from '../../hooks/useOnActive';
import { colors } from '../../theme/colors';

export default function SettingsScreen() {
  const [enabled, setEnabled] = useState(() => Blocker.isServiceEnabled());
  useOnActive(useCallback(() => setEnabled(Blocker.isServiceEnabled()), []));

  return (
    <SafeAreaView style={styles.screen} edges={['top', 'left', 'right']}>
      <ScrollView contentContainerStyle={styles.content}>
        <Text style={text.title}>Settings</Text>

        <Section title="Service">
          <Card>
            <View style={styles.row}>
              <StatusDot on={enabled} />
              <Text style={text.heading}>
                {enabled ? 'Accessibility service is on' : 'Accessibility service is off'}
              </Text>
            </View>
            <Text style={text.body}>
              Blocking needs this service. If Android ever turns it off, turn it on again here.
            </Text>
            <Button
              title="Open Accessibility settings"
              variant="secondary"
              onPress={() => void Blocker.openAccessibilitySettings()}
            />
            <Button title="Open App info" variant="secondary" onPress={() => void Linking.openSettings()} />
          </Card>
        </Section>

        <Section title="Privacy">
          <Card>
            <Text style={text.body}>
              Focus Blocker checks which app is open. It reads only the address bar of supported
              browsers and a few Settings pages (its own App info and Accessibility pages, and
              Private DNS while the adult filter is on).
            </Text>
            <Text style={text.body}>
              Nothing it reads is stored, logged or sent. It has no account, no ads and no
              analytics, makes no network calls, and its data is left out of Android backups.
            </Text>
          </Card>
        </Section>

        <Section title="About">
          <Card>
            <View style={styles.spread}>
              <Text style={text.heading}>Version</Text>
              <Text style={styles.value}>{Constants.expoConfig?.version ?? 'unknown'}</Text>
            </View>
            <Text style={text.body}>A personal blocker for one phone.</Text>
          </Card>
        </Section>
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
    paddingTop: 32,
    paddingBottom: 48,
    gap: 24,
  },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
  },
  spread: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  value: {
    color: colors.textSecondary,
    fontSize: 16,
    fontWeight: '600',
  },
});
