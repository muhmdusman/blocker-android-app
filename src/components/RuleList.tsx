import { useState, type ReactElement } from 'react';
import { FlatList, Pressable, StyleSheet, Text, TextInput, View } from 'react-native';

import Blocker from '../../modules/blocker';
import { colors } from '../theme/colors';
import { askToRemove } from '../utils/challenge';
import { Button } from './Button';

type Props = {
  kind: 'sites' | 'keywords';
  items: string[];
  header: ReactElement;
  /** Called after a rule was added, so the parent can reload the rules. */
  onAdded: () => void;
};

const copy = {
  sites: {
    placeholder: 'youtube.com',
    hint: 'Blocks the site and its subdomains in Chrome, Brave, Firefox, Edge, Samsung Internet, DuckDuckGo and Opera.',
    invalid: 'Enter a domain like youtube.com.',
    empty: 'No sites blocked yet.',
  },
  keywords: {
    placeholder: 'shorts',
    hint: 'Blocks any page whose address contains the word, including web searches for it. At least 3 characters.',
    invalid: 'Use at least 3 characters.',
    empty: 'No keywords blocked yet.',
  },
};

/** Blocked sites or keywords. Adding is instant; removing needs the challenge. */
export function RuleList({ kind, items, header, onAdded }: Props) {
  const [text, setText] = useState('');
  const [error, setError] = useState('');
  const strings = copy[kind];

  function add() {
    const added = kind === 'sites' ? Blocker.addSite(text) : Blocker.addKeyword(text);
    if (added === null) {
      setError(strings.invalid);
      return;
    }
    setText('');
    setError('');
    onAdded();
  }

  function remove(item: string) {
    if (kind === 'sites') {
      askToRemove(item, () => Blocker.requestRemoveSite(item));
    } else {
      askToRemove(`\u201C${item}\u201D`, () => Blocker.requestRemoveKeyword(item));
    }
  }

  return (
    <FlatList
      data={items}
      keyExtractor={(item) => item}
      contentContainerStyle={styles.list}
      keyboardShouldPersistTaps="handled"
      ListHeaderComponent={
        <View style={styles.header}>
          {header}
          <Text style={styles.hint}>{strings.hint}</Text>
          <TextInput
            value={text}
            onChangeText={(value) => {
              setText(value);
              setError('');
            }}
            onSubmitEditing={add}
            placeholder={strings.placeholder}
            placeholderTextColor={colors.textSecondary}
            autoCapitalize="none"
            autoCorrect={false}
            keyboardType={kind === 'sites' ? 'url' : 'default'}
            returnKeyType="done"
            accessibilityLabel={strings.placeholder}
            style={styles.input}
          />
          {error ? <Text style={styles.error}>{error}</Text> : null}
          <Button title="Block" onPress={add} />
        </View>
      }
      ListEmptyComponent={<Text style={styles.hint}>{strings.empty}</Text>}
      renderItem={({ item }) => (
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={`Unblock ${item}`}
          accessibilityHint="Opens the typing challenge to unblock it"
          onPress={() => remove(item)}
          style={({ pressed }) => [styles.row, pressed && styles.pressed]}
        >
          <Text style={styles.label} numberOfLines={1}>
            {item}
          </Text>
          <Text style={styles.action}>Unblock</Text>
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
  header: {
    gap: 12,
    marginBottom: 14,
  },
  hint: {
    color: colors.textSecondary,
    fontSize: 15,
    lineHeight: 22,
  },
  input: {
    minHeight: 56,
    paddingHorizontal: 16,
    borderRadius: 14,
    backgroundColor: colors.surface,
    color: colors.text,
    fontSize: 17,
  },
  error: {
    color: colors.error,
    fontSize: 15,
  },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 16,
    minHeight: 72,
    paddingHorizontal: 20,
    borderRadius: 14,
    backgroundColor: colors.surface,
  },
  pressed: {
    opacity: 0.8,
  },
  label: {
    flex: 1,
    color: colors.text,
    fontSize: 17,
    fontWeight: '600',
  },
  action: {
    color: colors.textSecondary,
    fontSize: 15,
    fontWeight: '600',
  },
});
