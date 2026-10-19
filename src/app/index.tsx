import { Redirect } from 'expo-router';
import { useCallback, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import Blocker, { type AppInfo } from '../../modules/blocker';
import { AppList } from '../components/AppList';
import { RuleList } from '../components/RuleList';
import { Tabs } from '../components/Tabs';
import { useOnActive } from '../hooks/useOnActive';
import { colors } from '../theme/colors';

type Tab = 'apps' | 'sites' | 'keywords';

const tabs: { value: Tab; label: string }[] = [
  { value: 'apps', label: 'Apps' },
  { value: 'sites', label: 'Sites' },
  { value: 'keywords', label: 'Keywords' },
];

function count(n: number, word: string) {
  return `${n} ${word}${n === 1 ? '' : 's'}`;
}

export default function Home() {
  const [enabled, setEnabled] = useState(() => Blocker.isServiceEnabled());
  const [tab, setTab] = useState<Tab>('apps');
  const [apps, setApps] = useState<AppInfo[] | null>(null);
  const [rules, setRules] = useState(() => Blocker.getRules());

  const reloadRules = useCallback(() => setRules(Blocker.getRules()), []);
  const refresh = useCallback(() => {
    setEnabled(Blocker.isServiceEnabled());
    reloadRules();
    Blocker.getApps().then(setApps, () => setApps([]));
  }, [reloadRules]);
  useOnActive(refresh);

  if (!enabled) return <Redirect href="/onboarding" />;

  const blockedApps = apps?.filter((a) => a.blocked).length ?? 0;
  const anything = blockedApps + rules.sites.length + rules.keywords.length > 0;

  const header = (
    <View style={styles.header}>
      <Text style={styles.title}>Focus Blocker</Text>
      <Text style={styles.subtitle}>
        Blocked: {count(blockedApps, 'app')}, {count(rules.sites.length, 'site')},{' '}
        {count(rules.keywords.length, 'keyword')}. Blocking is instant. Unblocking needs the
        typing challenge.
      </Text>
      {anything ? (
        <Text style={styles.note}>
          While anything is blocked, uninstalling Focus Blocker, its App info page and its
          Accessibility switch are blocked too.
        </Text>
      ) : null}
      <View style={styles.tabs}>
        <Tabs tabs={tabs} selected={tab} onSelect={setTab} />
      </View>
    </View>
  );

  return (
    <SafeAreaView style={styles.screen} edges={['top', 'left', 'right']}>
      {tab === 'apps' ? (
        <AppList apps={apps} header={header} onChange={setApps} />
      ) : (
        <RuleList
          key={tab}
          kind={tab}
          items={tab === 'sites' ? rules.sites : rules.keywords}
          header={header}
          onAdded={reloadRules}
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
  note: {
    color: colors.textSecondary,
    fontSize: 14,
    lineHeight: 20,
  },
  tabs: {
    marginTop: 12,
  },
});
