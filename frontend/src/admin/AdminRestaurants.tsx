import React, { useCallback, useEffect, useState } from 'react';
import { ActivityIndicator, Pressable, Text, TextInput, useWindowDimensions, View } from 'react-native';
import { api, ApiError } from '../api';
import { CATEGORY_EMOJI, CATEGORY_LABELS, CATEGORY_ORDER } from '../catalog';
import { KakaoMap } from '../home/KakaoMap';
import { DEMO_PLACE } from '../location';
import { C } from '../theme';
import type { AdminMenu, AdminRestaurant, Category, RestaurantSource } from '../types';
import { ui } from './ui';

type Props = { token: string; onUnauthorized: () => void };

type Form = { name: string; category: Category; lat: string; lng: string; hours: string; imageUrl: string };
type MenuForm = { menuId: number | null; name: string; price: string; ingredients: string };

const SOURCE_LABEL: Record<RestaurantSource, string> = { ADMIN: '관리자 등록', KAKAO: '카카오 장소', SEED: '데모 데이터' };
const EMPTY_MENU: MenuForm = { menuId: null, name: '', price: '', ingredients: '' };

function blankForm(): Form {
  return { name: '', category: 'KOREAN', lat: DEMO_PLACE.lat.toFixed(6), lng: DEMO_PLACE.lng.toFixed(6), hours: '', imageUrl: '' };
}

function toForm(r: AdminRestaurant): Form {
  return { name: r.name, category: r.category, lat: r.latitude.toFixed(6), lng: r.longitude.toFixed(6),
    hours: r.businessHours ?? '', imageUrl: r.imageUrl ?? '' };
}

export function AdminRestaurants({ token, onUnauthorized }: Props) {
  const { width } = useWindowDimensions();
  const wide = width >= 1000;
  const [query, setQuery] = useState('');
  const [list, setList] = useState<AdminRestaurant[]>([]);
  const [loading, setLoading] = useState(true);
  const [editing, setEditing] = useState<AdminRestaurant | null>(null);
  const [creating, setCreating] = useState(false);
  const [form, setForm] = useState<Form>(blankForm());
  const [menus, setMenus] = useState<AdminMenu[]>([]);
  const [menuForm, setMenuForm] = useState<MenuForm>(EMPTY_MENU);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [done, setDone] = useState('');

  const fail = useCallback((e: unknown, fallback: string) => {
    if (e instanceof ApiError && e.status === 401) { onUnauthorized(); return; }
    setError(e instanceof Error ? e.message : fallback);
  }, [onUnauthorized]);

  const load = useCallback(async (q: string) => {
    setLoading(true);
    try { setList(await api.adminRestaurants(token, q)); }
    catch (e) { fail(e, '식당 목록을 불러오지 못했어요.'); }
    finally { setLoading(false); }
  }, [token, fail]);

  useEffect(() => { void load(''); }, [load]);

  async function run(action: () => Promise<void>) {
    if (busy) return;
    setBusy(true); setError(''); setDone('');
    try { await action(); }
    catch (e) { fail(e, '요청을 처리하지 못했어요.'); }
    finally { setBusy(false); }
  }

  async function open(r: AdminRestaurant) {
    setCreating(false); setEditing(r); setForm(toForm(r)); setMenuForm(EMPTY_MENU); setConfirmDelete(false);
    setError(''); setDone('');
    try { setMenus(await api.adminMenus(token, r.restaurantId)); }
    catch (e) { fail(e, '메뉴를 불러오지 못했어요.'); }
  }

  function startCreate() {
    setEditing(null); setCreating(true); setForm(blankForm()); setMenus([]); setMenuForm(EMPTY_MENU); setConfirmDelete(false);
    setError(''); setDone('');
  }

  function closeEditor() {
    setEditing(null); setCreating(false); setMenus([]); setConfirmDelete(false);
  }

  async function saveRestaurant() {
    const lat = Number(form.lat), lng = Number(form.lng);
    if (!form.name.trim()) { setError('식당 이름을 입력해 주세요.'); return; }
    if (!form.lat.trim() || !form.lng.trim() || !Number.isFinite(lat) || !Number.isFinite(lng)) {
      setError('위도·경도를 숫자로 입력하거나 지도를 눌러 위치를 고르세요.'); return;
    }
    const body = { name: form.name.trim(), category: form.category, latitude: lat, longitude: lng,
      businessHours: form.hours.trim() || null, imageUrl: form.imageUrl.trim() || null };
    await run(async () => {
      const saved = editing ? await api.updateRestaurant(token, editing.restaurantId, body) : await api.createRestaurant(token, body);
      setDone(editing ? `‘${saved.name}’ 정보를 저장했어요.` : `‘${saved.name}’을(를) 추가했어요. 이제 메뉴를 등록해 주세요.`);
      setEditing(saved); setCreating(false); setForm(toForm(saved));
      if (!editing) setMenus([]);
      await load(query);
    });
  }

  async function removeRestaurant() {
    if (!editing) return;
    if (!confirmDelete) { setConfirmDelete(true); return; }
    await run(async () => {
      await api.deleteRestaurant(token, editing.restaurantId);
      setDone(`‘${editing.name}’을(를) 삭제했어요.`);
      closeEditor();
      await load(query);
    });
  }

  async function saveMenu() {
    if (!editing) return;
    const price = Number(menuForm.price);
    if (!menuForm.name.trim()) { setError('메뉴 이름을 입력해 주세요.'); return; }
    if (!menuForm.price.trim() || !Number.isInteger(price) || price < 0) { setError('가격은 0 이상의 정수로 입력해 주세요.'); return; }
    const ingredients = menuForm.ingredients.split(/[,\n]/).map(i => i.trim()).filter(Boolean);
    const body = { name: menuForm.name.trim(), price, ingredients };
    await run(async () => {
      const saved = menuForm.menuId ? await api.updateMenu(token, menuForm.menuId, body) : await api.createMenu(token, editing.restaurantId, body);
      setMenus(old => menuForm.menuId ? old.map(m => m.menuId === saved.menuId ? saved : m) : [...old, saved]);
      setDone(`메뉴 ‘${saved.name}’을(를) 저장했어요.${saved.ingredientsComplete ? '' : ' 식재료가 비어 있어 추천에서는 빠져요.'}`);
      setMenuForm(EMPTY_MENU);
      await load(query);
    });
  }

  async function removeMenu(menu: AdminMenu) {
    await run(async () => {
      await api.deleteMenu(token, menu.menuId);
      setMenus(old => old.filter(m => m.menuId !== menu.menuId));
      if (menuForm.menuId === menu.menuId) setMenuForm(EMPTY_MENU);
      setDone(`메뉴 ‘${menu.name}’을(를) 삭제했어요.`);
      await load(query);
    });
  }

  const set = (patch: Partial<Form>) => setForm(old => ({ ...old, ...patch }));
  const lat = Number(form.lat), lng = Number(form.lng);
  const validPoint = form.lat.trim() !== '' && form.lng.trim() !== '' && Number.isFinite(lat) && Number.isFinite(lng)
    && Math.abs(lat) <= 90 && Math.abs(lng) <= 180;
  const showEditor = creating || editing !== null;

  const listPanel = <View style={{ flex: wide ? 1 : undefined }}>
    <View style={[ui.row, { marginBottom: 12 }]}>
      <View style={{ flex: 1 }}>
        <Text style={ui.title}>식당·메뉴 관리</Text>
        <Text style={ui.sub}>식당 {list.length}곳 · 추가한 식당은 사용자 홈의 지도와 추천에 바로 반영돼요.</Text>
      </View>
      <Pressable onPress={startCreate} style={ui.primary} accessibilityRole="button"><Text style={ui.primaryText}>+ 새 식당</Text></Pressable>
    </View>
    <View style={[ui.row, { marginBottom: 12 }]}>
      <TextInput value={query} onChangeText={setQuery} placeholder="식당 이름으로 검색" placeholderTextColor={C.faint}
        style={[ui.input, { flex: 1 }]} onSubmitEditing={() => { void load(query); }} accessibilityLabel="식당 검색" />
      <Pressable onPress={() => { void load(query); }} style={ui.secondary} accessibilityRole="button"><Text style={ui.secondaryText}>검색</Text></Pressable>
    </View>
    {loading && <ActivityIndicator color={C.red} style={{ marginVertical: 16 }} />}
    {!loading && list.length === 0 && <Text style={ui.empty}>조건에 맞는 식당이 없어요.</Text>}
    {list.map(r => {
      const active = editing?.restaurantId === r.restaurantId;
      return <Pressable key={r.restaurantId} onPress={() => { void open(r); }} accessibilityRole="button"
        style={[ui.card, ui.row, active && { borderColor: C.red }]}>
        <Text style={{ fontSize: 24 }}>{CATEGORY_EMOJI[r.category]}</Text>
        <View style={{ flex: 1 }}>
          <View style={ui.row}>
            <Text style={{ color: C.text, fontWeight: '800', fontSize: 15, flexShrink: 1 }} numberOfLines={1}>{r.name}</Text>
            <View style={[ui.badge, r.source === 'ADMIN' && ui.badgeAdmin]}>
              <Text style={[ui.badgeText, r.source === 'ADMIN' && ui.badgeAdminText]}>{SOURCE_LABEL[r.source]}</Text>
            </View>
          </View>
          <Text style={ui.sub} numberOfLines={1}>
            {CATEGORY_LABELS[r.category]} · 메뉴 {r.menuCount}개 · {r.businessHours ?? '영업시간 미등록'}
          </Text>
        </View>
      </Pressable>;
    })}
  </View>;

  const editorPanel = showEditor && <View style={{ flex: wide ? 1.2 : undefined }}>
    <View style={ui.card}>
      <View style={ui.row}>
        <Text style={[ui.title, { flex: 1 }]}>{editing ? '식당 정보 수정' : '새 식당 추가'}</Text>
        <Pressable onPress={closeEditor} accessibilityRole="button"><Text style={ui.danger}>닫기</Text></Pressable>
      </View>
      <Text style={ui.label}>식당 이름</Text>
      <TextInput value={form.name} onChangeText={v => set({ name: v })} maxLength={100} style={ui.input}
        placeholder="예: 궁동 김밥천국" placeholderTextColor={C.faint} accessibilityLabel="식당 이름" />
      <Text style={ui.label}>카테고리</Text>
      <View style={ui.wrap}>
        {CATEGORY_ORDER.map(c => <Pressable key={c} onPress={() => set({ category: c })} accessibilityRole="radio"
          accessibilityState={{ selected: form.category === c }} style={[ui.chip, form.category === c && ui.chipOn]}>
          <Text style={[ui.chipText, form.category === c && ui.chipTextOn]}>{CATEGORY_EMOJI[c]} {CATEGORY_LABELS[c]}</Text>
        </Pressable>)}
      </View>
      <Text style={ui.label}>위치 · 지도를 누르면 노란 핀 위치로 입력돼요</Text>
      <View style={{ height: 280, marginBottom: 10 }}>
        <KakaoMap center={validPoint ? { lat, lng } : { lat: DEMO_PLACE.lat, lng: DEMO_PLACE.lng }} restaurants={[]} selectedId={null}
          onSelect={() => {}} picked={validPoint ? { lat, lng } : null}
          onPick={(pLat, pLng) => set({ lat: pLat.toFixed(6), lng: pLng.toFixed(6) })} />
      </View>
      <View style={ui.row}>
        <TextInput value={form.lat} onChangeText={v => set({ lat: v })} style={[ui.input, { flex: 1 }]} placeholder="위도"
          placeholderTextColor={C.faint} accessibilityLabel="위도" />
        <TextInput value={form.lng} onChangeText={v => set({ lng: v })} style={[ui.input, { flex: 1 }]} placeholder="경도"
          placeholderTextColor={C.faint} accessibilityLabel="경도" />
      </View>
      <Text style={ui.label}>영업시간 (선택)</Text>
      <TextInput value={form.hours} onChangeText={v => set({ hours: v })} style={ui.input} placeholder="10:30-21:00 · 비우면 '정보 없음'"
        placeholderTextColor={C.faint} accessibilityLabel="영업시간" />
      <Text style={ui.label}>사진 주소 (선택)</Text>
      <TextInput value={form.imageUrl} onChangeText={v => set({ imageUrl: v })} style={ui.input} placeholder="/images/food/r01.jpg 또는 https://…"
        placeholderTextColor={C.faint} accessibilityLabel="사진 주소" autoCapitalize="none" />
      <View style={[ui.row, { marginTop: 16 }]}>
        <Pressable onPress={() => { void saveRestaurant(); }} disabled={busy} style={[ui.primary, { flex: 1 }, busy && ui.dim]} accessibilityRole="button">
          {busy ? <ActivityIndicator color={C.white} /> : <Text style={ui.primaryText}>{editing ? '변경 저장' : '식당 추가'}</Text>}
        </Pressable>
        {editing && <Pressable onPress={() => { void removeRestaurant(); }} disabled={busy} style={[ui.secondary, confirmDelete && { borderColor: C.red }]}
          accessibilityRole="button"><Text style={[ui.secondaryText, confirmDelete && { color: C.red }]}>{confirmDelete ? '한 번 더 누르면 삭제' : '식당 삭제'}</Text></Pressable>}
      </View>
      {confirmDelete && <Text style={ui.sub}>삭제하면 이 식당의 메뉴와 추천 기록도 함께 지워져요.</Text>}
    </View>

    {editing && <View style={ui.card}>
      <Text style={ui.title}>메뉴 {menus.length}개</Text>
      <Text style={ui.sub}>식재료를 쉼표로 구분해 입력하세요. 식재료가 비어 있으면 알레르기 안전을 위해 추천에서 빠져요.</Text>
      {menus.map(m => <View key={m.menuId} style={[ui.row, { paddingVertical: 10, borderBottomWidth: 1, borderBottomColor: C.line }]}>
        <View style={{ flex: 1 }}>
          <Text style={{ color: C.text, fontWeight: '700' }}>{m.name} · {m.price.toLocaleString()}원</Text>
          <Text style={ui.sub} numberOfLines={2}>{m.ingredients.length ? m.ingredients.join(', ') : '식재료 미등록 · 추천 제외'}</Text>
        </View>
        <Pressable onPress={() => setMenuForm({ menuId: m.menuId, name: m.name, price: String(m.price), ingredients: m.ingredients.join(', ') })}
          accessibilityRole="button"><Text style={ui.secondaryText}>수정</Text></Pressable>
        <Pressable onPress={() => { void removeMenu(m); }} disabled={busy} accessibilityRole="button"><Text style={ui.danger}>삭제</Text></Pressable>
      </View>)}
      <Text style={ui.label}>{menuForm.menuId ? '메뉴 수정' : '메뉴 추가'}</Text>
      <View style={ui.row}>
        <TextInput value={menuForm.name} onChangeText={v => setMenuForm(o => ({ ...o, name: v }))} style={[ui.input, { flex: 2 }]}
          placeholder="메뉴 이름" placeholderTextColor={C.faint} accessibilityLabel="메뉴 이름" maxLength={100} />
        <TextInput value={menuForm.price} onChangeText={v => setMenuForm(o => ({ ...o, price: v.replace(/[^0-9]/g, '') }))} style={[ui.input, { flex: 1 }]}
          placeholder="가격(원)" placeholderTextColor={C.faint} accessibilityLabel="가격" keyboardType="number-pad" />
      </View>
      <TextInput value={menuForm.ingredients} onChangeText={v => setMenuForm(o => ({ ...o, ingredients: v }))} style={[ui.input, { marginTop: 8 }]}
        placeholder="식재료: 쌀, 달걀, 대두" placeholderTextColor={C.faint} accessibilityLabel="식재료" />
      <View style={[ui.row, { marginTop: 10 }]}>
        <Pressable onPress={() => { void saveMenu(); }} disabled={busy} style={[ui.primary, { flex: 1 }, busy && ui.dim]} accessibilityRole="button">
          <Text style={ui.primaryText}>{menuForm.menuId ? '메뉴 저장' : '메뉴 추가'}</Text>
        </Pressable>
        {menuForm.menuId && <Pressable onPress={() => setMenuForm(EMPTY_MENU)} style={ui.secondary} accessibilityRole="button">
          <Text style={ui.secondaryText}>취소</Text></Pressable>}
      </View>
    </View>}
  </View>;

  return <View>
    {!!error && <Text style={ui.error} accessibilityRole="alert">{error}</Text>}
    {!!done && <Text style={ui.ok}>{done}</Text>}
    {wide
      ? <View style={{ flexDirection: 'row', gap: 20, alignItems: 'flex-start' }}>{listPanel}{editorPanel}</View>
      : <View>{editorPanel}{listPanel}</View>}
  </View>;
}
