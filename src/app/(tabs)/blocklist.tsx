import { useCallback, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import Blocker, { type AppInfo } from '../../../modules/blocker';
import { AppList } from '../../components/AppList';
import { text } from '../../components/Card';
import { RuleList } from '../../components/RuleList';
import { Tabs } from '../../components/Tabs';
import { useOnActive } from '../../hooks/useOnActive';
import { colors } from '../../theme/colors';

type Tab = 'apps' | 'sites' | 'keywords';

export default function Blocklist() {
  const [tab, setTab] = useState<Tab>('apps');
  const [apps, setApps] = useState<AppInfo[] | null>(null);
  const [rules, setRules] = useState(() => Blocker.getRules());

  const reloadRules = useCallback(() => setRules(Blocker.getRules()), []);
  const refresh = useCallback(() => {
    reloadRules();
    Blocker.getApps().then(setApps, () => setApps([]));
  }, [reloadRules]);
  useOnActive(refresh);

  const blockedApps = apps?.filter((a) => a.blocked).length ?? 0;
  const tabs: { value: Tab; label: string }[] = [
    { value: 'apps', label: `Apps ${blockedApps}` },
    { value: 'sites', label: `Sites ${rules.sites.length}` },
    { value: 'keywords', label: `Words ${rules.keywords.length}` },
  ];

  const header = (
    <View style={styles.header}>
      <Text style={text.title}>Blocklist</Text>
      <Text style={text.body}>Tap to block at once. Unblocking needs the typing challenge.</Text>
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
    marginTop: 8,
    marginBottom: 14,
  },
  tabs: {
    marginTop: 12,
  },
});
