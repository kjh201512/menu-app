import React, { useState } from 'react';
import { Pressable, SafeAreaView, ScrollView, StyleSheet, Text, View } from 'react-native';
import { StatusBar } from 'expo-status-bar';
import { C } from '../theme';
import type { User } from '../types';
import { AdminRestaurants } from './AdminRestaurants';
import { AdminUsers } from './AdminUsers';

type Tab = 'restaurants' | 'users';
type Props = { token: string; me: User; onClose: () => void; onUnauthorized: () => void };

const TABS: { key: Tab; label: string }[] = [
  { key: 'restaurants', label: '식당·메뉴 관리' },
  { key: 'users', label: '사용자 관리' },
];

export function AdminScreen({ token, me, onClose, onUnauthorized }: Props) {
  const [tab, setTab] = useState<Tab>(TABS[0].key);
  return <SafeAreaView style={s.page}>
    <StatusBar style="light" />
    <View style={s.header}>
      <Pressable onPress={onClose} accessibilityRole="button" style={s.back}><Text style={s.backText}>← 홈으로</Text></Pressable>
      <Text style={s.brand}>오늘 한 끼 <Text style={s.brandSub}>관리자</Text></Text>
      <Text style={s.me} numberOfLines={1}>{me.email}</Text>
    </View>
    <View style={s.tabs}>
      {TABS.map(t => <Pressable key={t.key} onPress={() => setTab(t.key)} accessibilityRole="tab" accessibilityState={{ selected: tab === t.key }}
        style={[s.tab, tab === t.key && s.tabOn]}>
        <Text style={[s.tabText, tab === t.key && s.tabTextOn]}>{t.label}</Text>
      </Pressable>)}
    </View>
    <ScrollView contentContainerStyle={s.body} keyboardShouldPersistTaps="handled">
      {tab === 'restaurants' && <AdminRestaurants token={token} onUnauthorized={onUnauthorized} />}
      {tab === 'users' && <AdminUsers token={token} me={me} onUnauthorized={onUnauthorized} />}
    </ScrollView>
  </SafeAreaView>;
}

const s = StyleSheet.create({
  page: { flex: 1, backgroundColor: C.bg },
  header: { flexDirection: 'row', alignItems: 'center', gap: 14, paddingHorizontal: 20, paddingVertical: 14, borderBottomWidth: 1, borderBottomColor: C.line },
  back: { paddingVertical: 6 },
  backText: { color: C.sub, fontWeight: '700' },
  brand: { color: C.red, fontSize: 20, fontWeight: '900', flex: 1 },
  brandSub: { color: C.text, fontSize: 14, fontWeight: '700' },
  me: { color: C.faint, fontSize: 12, maxWidth: 220 },
  tabs: { flexDirection: 'row', paddingHorizontal: 20, borderBottomWidth: 1, borderBottomColor: C.line },
  tab: { paddingVertical: 14, paddingHorizontal: 16, borderBottomWidth: 3, borderBottomColor: 'transparent' },
  tabOn: { borderBottomColor: C.red },
  tabText: { color: C.faint, fontWeight: '700' },
  tabTextOn: { color: C.text },
  body: { padding: 20, paddingBottom: 60, width: '100%', maxWidth: 1100, alignSelf: 'center' },
});
