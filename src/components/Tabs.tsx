import { Pressable, StyleSheet, Text, View } from 'react-native';

import { colors } from '../theme/colors';

type Props<T extends string> = {
  tabs: { value: T; label: string }[];
  selected: T;
  onSelect: (value: T) => void;
};

export function Tabs<T extends string>({ tabs, selected, onSelect }: Props<T>) {
  return (
    <View style={styles.row} accessibilityRole="tablist">
      {tabs.map((tab) => {
        const active = tab.value === selected;
        return (
          <Pressable
            key={tab.value}
            accessibilityRole="tab"
            accessibilityState={{ selected: active }}
            onPress={() => onSelect(tab.value)}
            style={[styles.tab, { backgroundColor: active ? colors.accent : colors.surface }]}
          >
            <Text style={[styles.label, { color: active ? colors.onAccent : colors.text }]}>
              {tab.label}
            </Text>
          </Pressable>
        );
      })}
    </View>
  );
}

const styles = StyleSheet.create({
  row: {
    flexDirection: 'row',
    gap: 8,
  },
  tab: {
    flex: 1,
    minHeight: 56,
    borderRadius: 14,
    alignItems: 'center',
    justifyContent: 'center',
  },
  label: {
    fontSize: 16,
    fontWeight: '700',
  },
});
