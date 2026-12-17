import React, { useCallback, useEffect, useState } from 'react';
import { ActivityIndicator, Pressable, Text, View } from 'react-native';
import { api, ApiError } from '../api';
import { C } from '../theme';
import type { AdminUser, Role, User } from '../types';
import { ui } from './ui';

type Props = { token: string; me: User; onUnauthorized: () => void };

export function AdminUsers({ token, me, onUnauthorized }: Props) {
  const [users, setUsers] = useState<AdminUser[]>([]);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [error, setError] = useState('');
  const [done, setDone] = useState('');

  const fail = useCallback((e: unknown, fallback: string) => {
    if (e instanceof ApiError && e.status === 401) { onUnauthorized(); return; }
    setError(e instanceof Error ? e.message : fallback);
  }, [onUnauthorized]);

  const load = useCallback(async () => {
    setLoading(true); setError('');
    try { setUsers(await api.adminUsers(token)); }
    catch (e) { fail(e, '사용자 목록을 불러오지 못했어요.'); }
    finally { setLoading(false); }
  }, [token, fail]);

  useEffect(() => { void load(); }, [load]);

  async function change(user: AdminUser, role: Role) {
    if (busyId !== null) return;
    setBusyId(user.userId); setError(''); setDone('');
    try {
      const updated = await api.changeRole(token, user.userId, role);
      setUsers(old => old.map(u => u.userId === updated.userId ? updated : u));
      setDone(`${updated.email}의 권한을 ${updated.role === 'ADMIN' ? '관리자' : '일반 사용자'}로 바꿨어요.`);
    } catch (e) { fail(e, '권한을 바꾸지 못했어요.'); }
    finally { setBusyId(null); }
  }

  const admins = users.filter(u => u.role === 'ADMIN').length;
  return <View>
    <View style={[ui.row, { marginBottom: 12 }]}>
      <View style={{ flex: 1 }}>
        <Text style={ui.title}>사용자 관리</Text>
        <Text style={ui.sub}>가입자 {users.length}명 · 관리자 {admins}명. 관리자는 식당·메뉴와 사용자 권한을 관리할 수 있어요.</Text>
      </View>
      <Pressable onPress={() => { void load(); }} style={ui.secondary} accessibilityRole="button"><Text style={ui.secondaryText}>새로고침</Text></Pressable>
    </View>
    {!!error && <Text style={ui.error} accessibilityRole="alert">{error}</Text>}
    {!!done && <Text style={ui.ok}>{done}</Text>}
    {loading && <ActivityIndicator color={C.red} style={{ marginVertical: 20 }} />}
    {!loading && users.length === 0 && <Text style={ui.empty}>가입한 사용자가 없어요.</Text>}
    {users.map(u => {
      const self = u.userId === me.id;
      const admin = u.role === 'ADMIN';
      return <View key={u.userId} style={[ui.card, ui.row]}>
        <View style={{ flex: 1 }}>
          <View style={ui.row}>
            <Text style={{ color: C.text, fontWeight: '800', fontSize: 15 }} numberOfLines={1}>{u.nickname}</Text>
            <View style={[ui.badge, admin && ui.badgeAdmin]}><Text style={[ui.badgeText, admin && ui.badgeAdminText]}>{admin ? '관리자' : '일반'}</Text></View>
            {self && <Text style={ui.sub}>나</Text>}
          </View>
          <Text style={ui.sub} numberOfLines={1}>{u.email} · 가입 {u.createdAt.slice(0, 10)} · 온보딩 {u.onboardingCompleted ? '완료' : '미완료'}</Text>
        </View>
        <Pressable disabled={self || busyId !== null} onPress={() => { void change(u, admin ? 'USER' : 'ADMIN'); }}
          style={[ui.secondary, (self || busyId !== null) && ui.dim]} accessibilityRole="button"
          accessibilityLabel={`${u.email} ${admin ? '일반 사용자로 변경' : '관리자로 지정'}`}>
          {busyId === u.userId ? <ActivityIndicator color={C.red} />
            : <Text style={ui.secondaryText}>{self ? '본인' : admin ? '일반으로 변경' : '관리자로 지정'}</Text>}
        </Pressable>
      </View>;
    })}
  </View>;
}
