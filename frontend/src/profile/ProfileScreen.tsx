import React, { useMemo, useRef, useState } from 'react';
import { ActivityIndicator, Pressable, SafeAreaView, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { StatusBar } from 'expo-status-bar';
import { api, ApiError } from '../api';
import { CATEGORY_EMOJI, CATEGORY_LABELS, CATEGORY_ORDER, PRESET_INGREDIENTS } from '../catalog';
import { addRestriction } from '../profileRules';
import { C } from '../theme';
import type { Category, Profile, Restriction, RestrictionType } from '../types';

type Props = {
  token: string;
  email: string;
  profile: Profile;
  onSaved: (profile: Profile) => void;
  onCancel: () => void;
  onUnauthorized: () => void;
};

function sameList(a: string[], b: string[]): boolean {
  return a.length === b.length && [...a].sort().join('|') === [...b].sort().join('|');
}

export function ProfileScreen({ token, email, profile, onSaved, onCancel, onUnauthorized }: Props) {
  const [nickname, setNickname] = useState(profile.nickname);
  const [categories, setCategories] = useState<Category[]>(profile.preferences);
  const [items, setItems] = useState<Restriction[]>(profile.restrictions);
  const [type, setType] = useState<RestrictionType>('ALLERGY');
  const [custom, setCustom] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const lock = useRef(false);

  const dirty = useMemo(() => nickname.trim() !== profile.nickname
    || !sameList(categories, profile.preferences)
    || !sameList(items.map(i => `${i.ingredientName}:${i.type}`), profile.restrictions.map(i => `${i.ingredientName}:${i.type}`)),
  [nickname, categories, items, profile]);

  function toggle(c: Category) {
    setCategories(old => old.includes(c) ? old.filter(x => x !== c) : [...old, c]);
  }

  function add(raw: string) {
    if (busy) return;
    try { setItems(addRestriction(items, raw, type)); setCustom(''); setError(''); }
    catch (e) { setError(e instanceof Error ? e.message : '추가하지 못했어요.'); }
  }

  async function save() {
    if (lock.current) return;
    const name = nickname.trim();
    if (!name) { setError('닉네임을 입력해 주세요.'); return; }
    if (!categories.length) { setError('선호 카테고리를 1개 이상 선택해 주세요.'); return; }
    if (custom.trim()) { setError('직접 입력한 식재료를 먼저 추가하거나 입력란을 비워 주세요.'); return; }
    lock.current = true; setBusy(true); setError('');
    try {
      const saved = await api.updateProfile(token, { nickname: name, categories, items });
      onSaved(saved);
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) { onUnauthorized(); return; }
      const detail = e instanceof ApiError && Object.values(e.fieldErrors)[0];
      setError(`${detail || (e instanceof Error ? e.message : '저장하지 못했어요.')} 기존 설정은 그대로 유지돼요.`);
    } finally { lock.current = false; setBusy(false); }
  }

  const chip = (key: string, label: string, selected: boolean, action: () => void) => <Pressable key={key} disabled={busy}
    onPress={action} accessibilityRole="checkbox" accessibilityState={{ checked: selected }} style={[s.chip, selected && s.chipOn]}>
    <Text style={[s.chipText, selected && s.chipTextOn]}>{label}</Text>
  </Pressable>;

  return <SafeAreaView style={s.page}>
    <StatusBar style="light" />
    <View style={s.header}>
      <Pressable onPress={onCancel} disabled={busy} accessibilityRole="button" style={s.back}><Text style={s.backText}>← 홈으로</Text></Pressable>
      <Text style={s.brand}>오늘 한 끼</Text>
    </View>
    <ScrollView contentContainerStyle={s.body} keyboardShouldPersistTaps="handled">
      <Text style={s.title}>내 프로필</Text>
      <Text style={s.account}>{email}</Text>

      <View style={s.card}>
        <Text style={s.label}>닉네임</Text>
        <TextInput value={nickname} onChangeText={setNickname} editable={!busy} maxLength={20} placeholder="닉네임"
          placeholderTextColor={C.faint} style={s.input} accessibilityLabel="닉네임" />
      </View>

      <View style={s.card}>
        <Text style={s.label}>선호 카테고리 · {categories.length}개</Text>
        <Text style={s.hint}>선택한 카테고리를 추천 순위에 우선 반영해요.</Text>
        <View style={s.wrap}>
          {CATEGORY_ORDER.map(c => chip(c, `${CATEGORY_EMOJI[c]}  ${CATEGORY_LABELS[c]}`, categories.includes(c), () => toggle(c)))}
        </View>
      </View>

      <View style={s.card}>
        <Text style={s.label}>알레르기 · 비선호 식재료 · {items.length}개</Text>
        <Text style={s.hint}>등록한 재료가 들어간 메뉴는 추천과 지도에서 빠져요.</Text>
        <View style={s.wrap}>
          {chip('ALLERGY', '알레르기로 추가', type === 'ALLERGY', () => setType('ALLERGY'))}
          {chip('DISLIKE', '비선호로 추가', type === 'DISLIKE', () => setType('DISLIKE'))}
        </View>
        <View style={s.wrap}>
          {PRESET_INGREDIENTS.map(i => <Pressable key={i} disabled={busy} onPress={() => add(i)} style={s.preset} accessibilityRole="button">
            <Text style={s.presetText}>+ {i}</Text>
          </Pressable>)}
        </View>
        <View style={s.inline}>
          <TextInput value={custom} onChangeText={setCustom} editable={!busy} placeholder="직접 입력 (예: 고수)" placeholderTextColor={C.faint}
            style={[s.input, s.flex]} onSubmitEditing={() => add(custom)} accessibilityLabel="식재료 직접 입력" maxLength={100} />
          <Pressable onPress={() => add(custom)} disabled={busy} style={s.add} accessibilityRole="button"><Text style={s.addText}>추가</Text></Pressable>
        </View>
        {items.length === 0 && <Text style={s.hint}>등록된 식재료가 없어요.</Text>}
        {items.map(item => <View key={item.ingredientName} style={s.item}>
          <View style={s.flex}>
            <Text style={s.itemName}>{item.ingredientName}</Text>
            <Text style={s.itemType}>{item.type === 'ALLERGY' ? '알레르기' : '비선호'}</Text>
          </View>
          <Pressable disabled={busy} onPress={() => setItems(old => old.filter(i => i.ingredientName !== item.ingredientName))}
            accessibilityRole="button" accessibilityLabel={`${item.ingredientName} 삭제`}><Text style={s.remove}>삭제</Text></Pressable>
        </View>)}
      </View>

      {!!error && <Text style={s.error} accessibilityRole="alert">{error}</Text>}
      <Pressable onPress={() => { void save(); }} disabled={busy || !dirty} style={[s.save, (busy || !dirty) && s.dim]} accessibilityRole="button">
        {busy ? <ActivityIndicator color={C.white} /> : <Text style={s.saveText}>{dirty ? '저장하기' : '변경된 내용이 없어요'}</Text>}
      </Pressable>
      <Text style={s.foot}>저장하면 다음 추천부터 바뀐 설정이 반영돼요.</Text>
    </ScrollView>
  </SafeAreaView>;
}

const s = StyleSheet.create({
  page: { flex: 1, backgroundColor: C.bg },
  flex: { flex: 1 },
  header: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', paddingHorizontal: 20, paddingVertical: 14,
    borderBottomWidth: 1, borderBottomColor: C.line },
  back: { paddingVertical: 6, paddingRight: 10 },
  backText: { color: C.sub, fontWeight: '700' },
  brand: { color: C.red, fontSize: 20, fontWeight: '900' },
  body: { padding: 20, paddingBottom: 60, width: '100%', maxWidth: 620, alignSelf: 'center' },
  title: { color: C.text, fontSize: 28, fontWeight: '800' },
  account: { color: C.faint, fontSize: 12, marginTop: 6, marginBottom: 18 },
  card: { backgroundColor: C.surface, borderRadius: 18, padding: 18, borderWidth: 1, borderColor: C.line, marginBottom: 14 },
  label: { color: C.text, fontWeight: '800', fontSize: 15, marginBottom: 6 },
  hint: { color: C.sub, fontSize: 12, lineHeight: 19, marginBottom: 12 },
  input: { backgroundColor: C.surface2, borderWidth: 1, borderColor: C.line, borderRadius: 12, padding: 13, color: C.text, fontSize: 15, marginTop: 6 },
  wrap: { flexDirection: 'row', flexWrap: 'wrap', gap: 8, marginBottom: 12 },
  chip: { borderRadius: 999, paddingHorizontal: 15, paddingVertical: 10, borderWidth: 1, borderColor: C.line, backgroundColor: C.surface2 },
  chipOn: { backgroundColor: C.red, borderColor: C.red },
  chipText: { color: C.sub, fontWeight: '600', fontSize: 13 },
  chipTextOn: { color: C.white, fontWeight: '800' },
  preset: { paddingVertical: 8, paddingHorizontal: 12, borderRadius: 10, backgroundColor: C.surface2, borderWidth: 1, borderColor: C.line },
  presetText: { color: C.text, fontSize: 13 },
  inline: { flexDirection: 'row', gap: 8, alignItems: 'center', marginBottom: 10 },
  add: { backgroundColor: C.red, borderRadius: 12, paddingHorizontal: 18, paddingVertical: 14, marginTop: 6 },
  addText: { color: C.white, fontWeight: '800' },
  item: { flexDirection: 'row', alignItems: 'center', padding: 12, borderRadius: 12, backgroundColor: C.surface2, marginTop: 8 },
  itemName: { color: C.text, fontWeight: '700' },
  itemType: { color: C.sub, fontSize: 12, marginTop: 2 },
  remove: { color: C.red, fontWeight: '700', padding: 6 },
  error: { color: C.white, backgroundColor: C.redSoft, borderColor: C.red, borderWidth: 1, borderRadius: 12, padding: 13, lineHeight: 21, marginBottom: 6 },
  save: { backgroundColor: C.red, borderRadius: 14, paddingVertical: 17, alignItems: 'center', marginTop: 10 },
  saveText: { color: C.white, fontWeight: '800', fontSize: 16 },
  dim: { opacity: 0.45 },
  foot: { color: C.faint, fontSize: 12, textAlign: 'center', marginTop: 12 },
});
