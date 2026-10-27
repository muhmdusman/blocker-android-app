import { router } from 'expo-router';
import { useCallback, useState } from 'react';
import { Alert, Pressable, ScrollView, StyleSheet, Switch, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import Blocker, { type PrivateDns } from '../../../modules/blocker';
import { Button } from '../../components/Button';
import { Card, Pill, Section, StatusDot, text } from '../../components/Card';
import { useOnActive } from '../../hooks/useOnActive';
import { colors } from '../../theme/colors';
import { askToRemove } from '../../utils/challenge';

const FAMILY_DNS = 'family.cloudflare-dns.com';

export default function Blocking() {
  const [rules, setRules] = useState(() => Blocker.getRules());
  const [dns, setDns] = useState<PrivateDns>(() => Blocker.getPrivateDns());
  const [blockedApps, setBlockedApps] = useState(0);

  const refresh = useCallback(() => {
    setRules(Blocker.getRules());
    setDns(Blocker.getPrivateDns());
    Blocker.getApps().then((apps) => setBlockedApps(apps.filter((a) => a.blocked).length), () => {});
  }, []);
  useOnActive(refresh);

  const protectedNow =
    rules.adult || blockedApps + rules.sites.length + rules.keywords.length > 0;

  function toggleAdult() {
    if (rules.adult) {
      askToRemove('the adult filter', () => Blocker.requestDisableAdultFilter(), 'Turn off the adult filter?');
      return;
    }
    Alert.alert(
      'Turn on the adult filter?',
      'It blocks adult sites and explicit searches. Turning it off later needs the typing challenge.',
      [
        { text: 'Cancel', style: 'cancel' },
        {
          text: 'Turn on',
          onPress: () => {
            Blocker.enableAdultFilter();
            refresh();
          },
        },
      ],
    );
  }

  return (
    <SafeAreaView style={styles.screen} edges={['top', 'left', 'right']}>
      <ScrollView contentContainerStyle={styles.content}>
        <Text style={text.title}>Focus Blocker</Text>

        <Card>
          <View style={styles.row}>
            <StatusDot on />
            <Text style={text.heading}>Blocking is active</Text>
          </View>
          <Text style={text.body}>
            Your blocks work even when this app is closed. Blocking is instant; unblocking needs
            the typing challenge.
          </Text>
        </Card>

        <View style={styles.stats}>
          <Stat label="Apps" value={blockedApps} />
          <Stat label="Sites" value={rules.sites.length} />
          <Stat label="Keywords" value={rules.keywords.length} />
        </View>

        <Section title="Content blocking">
          <Card>
            <Pressable
              accessibilityRole="switch"
              accessibilityLabel="Block adult content"
              accessibilityState={{ checked: rules.adult }}
              onPress={toggleAdult}
              style={styles.toggleRow}
            >
              <View style={styles.flex}>
                <Text style={text.heading}>Block adult content</Text>
                <Text style={text.body}>
                  Adult sites and explicit searches in supported browsers.
                </Text>
              </View>
              <View pointerEvents="none">
                <Switch
                  value={rules.adult}
                  trackColor={{ false: colors.background, true: colors.accent }}
                  thumbColor={rules.adult ? colors.onAccent : colors.textSecondary}
                />
              </View>
            </Pressable>
            {rules.adult ? <DnsStatus dns={dns} /> : null}
          </Card>
        </Section>

        <Section title="Protection">
          <Card>
            <View style={styles.spread}>
              <Text style={text.heading}>Uninstall protection</Text>
              <Pill label={protectedNow ? 'On' : 'Off'} on={protectedNow} />
            </View>
            <Text style={text.body}>
              {protectedNow
                ? 'Uninstalling Focus Blocker, its App info page and its Accessibility switch are covered by the block screen.'
                : 'Turns on by itself as soon as you block something.'}
            </Text>
          </Card>
        </Section>

        <Section title="How unblocking works">
          <Card>
            <Rule text="Unlock for 10 minutes, or remove a block, by typing 120 random characters in 90 seconds." />
            <Rule text="Leaving the challenge, giving up or running out of time starts a 5-minute cooldown." />
            <Rule text="Safe mode or adb from a computer still work, so you can't lock yourself out for good." />
          </Card>
        </Section>
      </ScrollView>
    </SafeAreaView>
  );
}

function Stat({ label, value }: { label: string; value: number }) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={`${value} ${label} blocked. Open the blocklist.`}
      onPress={() => router.navigate('/blocklist')}
      style={({ pressed }) => [styles.stat, pressed && styles.pressed]}
    >
      <Text style={styles.statValue}>{value}</Text>
      <Text style={styles.statLabel}>{label}</Text>
    </Pressable>
  );
}

function Rule({ text: body }: { text: string }) {
  return (
    <View style={styles.rule}>
      <View style={styles.bullet} />
      <Text style={[text.body, styles.flex]}>{body}</Text>
    </View>
  );
}

/** Whether Private DNS is set to Cloudflare for Families, and how to set it. */
function DnsStatus({ dns }: { dns: PrivateDns }) {
  if (!dns.supported) {
    return <Text style={text.body}>Private DNS needs Android 9 or newer.</Text>;
  }
  if (dns.familyFilter) {
    return (
      <View style={styles.dnsBox}>
        <View style={styles.row}>
          <StatusDot on />
          <Text style={styles.dnsTitle}>Private DNS filter is on</Text>
        </View>
        <Text style={text.body}>
          Adult sites are blocked in every app, not only browsers. Changing Private DNS is now
          covered by the block screen.
        </Text>
      </View>
    );
  }
  return (
    <View style={styles.dnsBox}>
      <View style={styles.row}>
        <StatusDot on={false} />
        <Text style={styles.dnsTitle}>
          {dns.hostname ? `Private DNS is ${dns.hostname}` : 'Private DNS is not set'}
        </Text>
      </View>
      <Text style={text.body}>
        Set it once to block adult sites in every app:
      </Text>
      <Text style={text.body}>1. Tap the button below, then Private DNS.</Text>
      <Text style={text.body}>2. Choose Private DNS provider hostname.</Text>
      <Text style={text.body}>3. Enter this hostname (long-press to copy):</Text>
      <Text selectable style={styles.hostname}>
        {FAMILY_DNS}
      </Text>
      <Text style={text.body}>4. Tap Save, then come back here.</Text>
      <Button title="Open network settings" onPress={() => void Blocker.openNetworkSettings()} />
    </View>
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
  flex: {
    flex: 1,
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
    gap: 12,
  },
  toggleRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 16,
    minHeight: 72,
  },
  stats: {
    flexDirection: 'row',
    gap: 10,
  },
  stat: {
    flex: 1,
    minHeight: 88,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: 18,
    backgroundColor: colors.surface,
  },
  pressed: {
    opacity: 0.8,
  },
  statValue: {
    color: colors.accent,
    fontSize: 28,
    fontWeight: '700',
  },
  statLabel: {
    color: colors.textSecondary,
    fontSize: 14,
    fontWeight: '600',
  },
  rule: {
    flexDirection: 'row',
    gap: 12,
  },
  bullet: {
    width: 6,
    height: 6,
    borderRadius: 3,
    marginTop: 8,
    backgroundColor: colors.accent,
  },
  dnsBox: {
    gap: 10,
    padding: 16,
    borderRadius: 14,
    backgroundColor: colors.background,
  },
  dnsTitle: {
    flex: 1,
    color: colors.text,
    fontSize: 16,
    fontWeight: '700',
  },
  hostname: {
    color: colors.accent,
    fontSize: 17,
    fontWeight: '700',
    paddingVertical: 8,
  },
});
