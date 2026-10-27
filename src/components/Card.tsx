import type { ReactNode } from 'react';
import { StyleSheet, Text, View } from 'react-native';

import { colors } from '../theme/colors';

/** A titled group of cards on a screen. */
export function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <View style={styles.section}>
      <Text style={styles.sectionTitle} accessibilityRole="header">
        {title}
      </Text>
      {children}
    </View>
  );
}

export function Card({ children }: { children: ReactNode }) {
  return <View style={styles.card}>{children}</View>;
}

/** A small "On" / "Off" style label. */
export function Pill({ label, on }: { label: string; on: boolean }) {
  return (
    <View style={[styles.pill, { backgroundColor: on ? colors.accent : colors.background }]}>
      <Text style={[styles.pillText, { color: on ? colors.onAccent : colors.textSecondary }]}>
        {label}
      </Text>
    </View>
  );
}

export function StatusDot({ on }: { on: boolean }) {
  return <View style={[styles.dot, { backgroundColor: on ? colors.accent : colors.error }]} />;
}

export const text = StyleSheet.create({
  title: {
    color: colors.text,
    fontSize: 30,
    fontWeight: '700',
  },
  heading: {
    color: colors.text,
    fontSize: 18,
    fontWeight: '700',
  },
  body: {
    color: colors.textSecondary,
    fontSize: 15,
    lineHeight: 22,
  },
});

const styles = StyleSheet.create({
  section: {
    gap: 10,
  },
  sectionTitle: {
    color: colors.textSecondary,
    fontSize: 13,
    fontWeight: '700',
    letterSpacing: 1,
    textTransform: 'uppercase',
    marginLeft: 4,
  },
  card: {
    gap: 12,
    padding: 20,
    borderRadius: 18,
    backgroundColor: colors.surface,
  },
  pill: {
    paddingHorizontal: 12,
    paddingVertical: 4,
    borderRadius: 999,
  },
  pillText: {
    fontSize: 13,
    fontWeight: '700',
  },
  dot: {
    width: 12,
    height: 12,
    borderRadius: 6,
  },
});
