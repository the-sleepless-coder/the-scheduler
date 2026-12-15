// VITE_API_URL이 있으면 그걸, 없으면 페이지를 연 호스트 기준으로 5004.
// → localhost로 열면 localhost:5004, LAN IP로 열면 그 IP:5004 (다른 기기 접속 대응)
const API_BASE =
  (import.meta.env.VITE_API_URL as string | undefined) ??
  `${window.location.protocol}//${window.location.hostname}:5004`;

export interface UserInfo {
  id: number;
  email: string;
  name: string;
}

export interface GoogleAuthResult {
  status: 'LOGIN_READY' | 'SIGNUP_REQUIRED' | 'LINK_REQUIRED' | 'LINK_CONFIRMATION_REQUIRED';
  email: string;
  name: string | null;
}

export interface GoogleConnection {
  enabled: boolean;
  connected: boolean;
  hasPassword: boolean;
}

export function googleAuthorizationUrl(path = '/oauth2/authorization/google') {
  return `${API_BASE}${path}`;
}

function mapAuthResponse(data: AuthResponse) {
  return {
    accessToken: data.accessToken,
    user: { id: data.user.id, email: data.user.email, name: data.user.username },
  };
}

interface ApiResponse<T> {
  code: number;
  message: string;
  timestamp: string;
  data: T;
}

interface AuthResponse {
  accessToken: string;
  user: {
    id: number;
    email: string;
    username: string;
  };
}

export interface RecurringItem {
  id: number;
  title: string;
  category: string | null;
}

export interface WeekItem {
  id: number;
  weekStart: string;
  title: string;
  category: string | null;
  // "0,2,4" (0=월). null이면 매일
  days: string | null;
}

export interface MemoItem {
  id: number;
  month: string;
  category: string;
  text: string;
  parentId: number | null;
  content: string | null;
  assigned: boolean;
  completed: boolean;
  position: number;
}

export interface MemoItemLog {
  id: number;
  memoItemId: number;
  date: string;
  label: string;
  count: number;
  unit: string;
}

export interface MindTopic {
  id: number;
  month: string;
  name: string;
  isFolder: boolean;
  content: string | null;
}

export interface MonthMemo {
  id: number;
  month: string; // YYYY-MM
  date: string; // YYYY-MM-DD
  category: string;
  content: string;
  createdAt: string;
}

export interface PeriodItem {
  id: number;
  startDate: string;
  endDate: string;
  title: string;
  category: string | null;
}

export interface Task {
  id: number;
  title: string;
  category: string | null;
  date: string;
  completed: boolean;
  memo: string | null;
  subItemId: number | null;
  position: number;
  isChore: boolean;
  highPriority: boolean;
  top3Order: number | null;
  startTime: string | null;
  endTime: string | null;
  recurringId: number | null;
  weekItemId: number | null;
  periodItemId: number | null;
  // 타임박스 복사본이면 원본 할일 id (To Do 목록엔 안 뜸)
  parentTaskId: number | null;
}

export function getToken() {
  return localStorage.getItem('accessToken');
}

let sessionVersion = 0;
let refreshFlight: { version: number; promise: Promise<string> } | null = null;

export function setSession(token: string, user: UserInfo) {
  sessionVersion += 1;
  localStorage.setItem('accessToken', token);
  localStorage.setItem('user', JSON.stringify(user));
  window.dispatchEvent(new Event('auth-session-changed'));
}

export function clearSession() {
  sessionVersion += 1;
  localStorage.removeItem('accessToken');
  localStorage.removeItem('user');
  window.dispatchEvent(new Event('auth-session-changed'));
}

window.addEventListener('storage', (event) => {
  if (event.key === 'user' || (event.key === 'accessToken' && event.newValue === null)) {
    sessionVersion += 1;
    window.dispatchEvent(new Event('auth-session-changed'));
  }
});

export function getUser(): UserInfo | null {
  const raw = localStorage.getItem('user');
  return raw ? (JSON.parse(raw) as UserInfo) : null;
}

async function responseError(response: Response): Promise<Error> {
  const body = await response.json().catch(() => null);
  const message = Array.isArray(body?.message)
    ? body.message[0]
    : body?.message ?? `요청 실패 (${response.status})`;
  return new Error(message);
}

function refreshAccessToken(version: number): Promise<string> {
  if (refreshFlight?.version === version) return refreshFlight.promise;

  const promise = (async () => {
    const response = await fetch(`${API_BASE}/api/auth/refresh`, {
      method: 'POST',
      credentials: 'include',
      headers: { 'X-Requested-With': 'XMLHttpRequest' },
    });
    if (!response.ok) {
      if (response.status === 401 && version === sessionVersion) clearSession();
      throw await responseError(response);
    }
    const { data } = (await response.json()) as ApiResponse<{ accessToken: string }>;
    if (version !== sessionVersion) throw new Error('인증 정보가 변경되었습니다.');
    localStorage.setItem('accessToken', data.accessToken);
    return data.accessToken;
  })().finally(() => {
    if (refreshFlight?.promise === promise) refreshFlight = null;
  });
  refreshFlight = { version, promise };
  return promise;
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const version = sessionVersion;
  const token = getToken();
  const send = (accessToken: string | null) => {
    const headers = new Headers(options.headers);
    headers.set('Content-Type', 'application/json');
    headers.set('X-Requested-With', 'XMLHttpRequest');
    if (accessToken) headers.set('Authorization', `Bearer ${accessToken}`);
    else headers.delete('Authorization');
    return fetch(`${API_BASE}/api${path}`, { ...options, credentials: 'include', headers });
  };
  const isBearerFailure = (response: Response) => response.status === 401 &&
    response.headers.get('WWW-Authenticate')?.startsWith('Bearer');
  const isSessionEndpoint = ['/auth/login', '/auth/register', '/auth/refresh', '/auth/logout',
    '/auth/google/result', '/auth/google/login', '/auth/google/signup', '/auth/google/cancel'].includes(path);

  let response = await send(token);
  if (!isSessionEndpoint && isBearerFailure(response)) {
    if (version !== sessionVersion) throw new Error('인증 정보가 변경되었습니다.');
    // 다른 요청이 이미 재발급했다면 새 토큰을 사용하고, 아니면 재발급 한 건을 공유한다.
    const currentToken = getToken();
    const accessToken = currentToken && currentToken !== token
      ? currentToken
      : await refreshAccessToken(version);
    if (version !== sessionVersion) throw new Error('인증 정보가 변경되었습니다.');
    response = await send(accessToken);
    if (isBearerFailure(response) && version === sessionVersion) clearSession();
  }
  if (!response.ok) throw await responseError(response);
  return response.json() as Promise<T>;
}

export const api = {
  googleOptions: () => request<ApiResponse<{ enabled: boolean }>>('/auth/google/options').then(({ data }) => data),
  googleConnection: () => request<ApiResponse<GoogleConnection>>('/auth/google/connection').then(({ data }) => data),
  googleResult: () => request<ApiResponse<GoogleAuthResult>>('/auth/google/result', { method: 'POST' }).then(({ data }) => data),
  googleLogin: () => request<ApiResponse<AuthResponse>>('/auth/google/login', { method: 'POST' })
    .then(({ data }) => mapAuthResponse(data)),
  googleSignup: (name: string, agreeGoogleLink: boolean) => request<ApiResponse<AuthResponse>>('/auth/google/signup', {
    method: 'POST', body: JSON.stringify({ name, agreeGoogleLink }),
  }).then(({ data }) => mapAuthResponse(data)),
  googleStartLink: (currentPassword: string) => request<ApiResponse<{ authorizationPath: string }>>('/auth/google/link/start', {
    method: 'POST', body: JSON.stringify({ currentPassword }),
  }).then(({ data }) => data),
  googleLink: (agreeGoogleLink: boolean) => request<ApiResponse<{ ok: boolean }>>('/auth/google/link', {
    method: 'POST', body: JSON.stringify({ agreeGoogleLink }),
  }).then(({ data }) => data),
  googleCancel: () => request<ApiResponse<{ ok: boolean }>>('/auth/google/cancel', { method: 'POST' }).then(({ data }) => data),
  logout: () => request<ApiResponse<{ ok: boolean }>>('/auth/logout', {
    method: 'POST',
  }).then(({ data }) => data),
  register: (email: string, password: string, name: string) =>
    request<ApiResponse<AuthResponse>>('/auth/register', {
      method: 'POST',
      body: JSON.stringify({ email, password, name }),
    }).then(({ data }) => ({
      accessToken: data.accessToken,
      user: { id: data.user.id, email: data.user.email, name: data.user.username },
    })),
  login: (email: string, password: string) =>
    request<ApiResponse<AuthResponse>>('/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    }).then(({ data }) => ({
      accessToken: data.accessToken,
      user: { id: data.user.id, email: data.user.email, name: data.user.username },
    })),
  changePassword: (currentPassword: string, newPassword: string) =>
    request<ApiResponse<{ ok: boolean }>>('/auth/change-password', {
      method: 'POST',
      body: JSON.stringify({ currentPassword, newPassword }),
    }).then(({ data }) => data),
  tasks: (date: string) => request<Task[]>(`/tasks?date=${date}`),
  categories: (month?: string) =>
    request<string[]>(
      month ? `/tasks/categories?month=${month}` : '/tasks/categories',
    ),
  tasksRange: (from: string, to: string) =>
    request<Task[]>(`/tasks/range?from=${from}&to=${to}`),
  recurring: () => request<RecurringItem[]>('/recurring'),
  createRecurring: (title: string, category?: string) =>
    request<RecurringItem>('/recurring', {
      method: 'POST',
      body: JSON.stringify({ title, category }),
    }),
  deleteRecurring: (id: number) =>
    request<{ ok: boolean }>(`/recurring/${id}`, { method: 'DELETE' }),
  weekItems: (from: string, to: string) =>
    request<WeekItem[]>(`/week-items?from=${from}&to=${to}`),
  createWeekItem: (
    weekStart: string,
    title: string,
    category?: string,
    days?: string,
  ) =>
    request<WeekItem>('/week-items', {
      method: 'POST',
      body: JSON.stringify({ weekStart, title, category, days }),
    }),
  deleteWeekItem: (id: number) =>
    request<{ ok: boolean }>(`/week-items/${id}`, { method: 'DELETE' }),
  periodItems: (from: string, to: string) =>
    request<PeriodItem[]>(`/period-items?from=${from}&to=${to}`),
  createPeriodItem: (data: {
    startDate: string;
    endDate: string;
    title: string;
    category?: string;
  }) =>
    request<PeriodItem>('/period-items', {
      method: 'POST',
      body: JSON.stringify(data),
    }),
  deletePeriodItem: (id: number) =>
    request<{ ok: boolean }>(`/period-items/${id}`, { method: 'DELETE' }),
  monthMemos: (month: string) =>
    request<MonthMemo[]>(`/month-memos?month=${month}`),
  saveMonthMemo: (
    date: string,
    category: string,
    content: string,
    id?: number,
  ) =>
    request<MonthMemo | { ok: boolean }>('/month-memos', {
      method: 'PUT',
      body: JSON.stringify({ date, category, content, ...(id ? { id } : {}) }),
    }),
  deleteMonthMemo: (id: number) =>
    request<{ ok: boolean }>(`/month-memos/${id}`, { method: 'DELETE' }),
  memoItems: (month: string) =>
    request<MemoItem[]>(`/memo-items?month=${month}`),
  createMemoItem: (
    month: string,
    category: string,
    text: string,
    parentId?: number,
  ) =>
    request<MemoItem>('/memo-items', {
      method: 'POST',
      body: JSON.stringify({ month, category, text, parentId }),
    }),
  updateMemoItem: (id: number, patch: Partial<MemoItem>) =>
    request<MemoItem>(`/memo-items/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(patch),
    }),
  deleteMemoItem: (id: number) =>
    request<{ ok: boolean }>(`/memo-items/${id}`, { method: 'DELETE' }),
  memoItemLogs: (memoItemId: number, from: string, to: string) =>
    request<MemoItemLog[]>(
      `/memo-item-logs?memoItemId=${memoItemId}&from=${from}&to=${to}`,
    ),
  memoItemLogLabels: (memoItemId: number) =>
    request<string[]>(`/memo-item-logs/labels?memoItemId=${memoItemId}`),
  memoItemLogUnits: (memoItemId: number) =>
    request<string[]>(`/memo-item-logs/units?memoItemId=${memoItemId}`),
  createMemoItemLog: (
    memoItemId: number,
    date: string,
    label: string,
    count: number,
    unit: string,
  ) =>
    request<MemoItemLog>('/memo-item-logs', {
      method: 'POST',
      body: JSON.stringify({ memoItemId, date, label, count, unit }),
    }),
  deleteMemoItemLog: (id: number) =>
    request<{ ok: boolean }>(`/memo-item-logs/${id}`, { method: 'DELETE' }),
  hiddenFolders: (month: string) =>
    request<string[]>(`/memo-items/hidden-folders?month=${month}`),
  renameFolder: (month: string, from: string, to: string) =>
    request<{ ok: boolean }>('/memo-items/rename-folder', {
      method: 'POST',
      body: JSON.stringify({ month, from, to }),
    }),
  deleteFolder: (month: string, category: string) =>
    request<{ ok: boolean }>('/memo-items/delete-folder', {
      method: 'POST',
      body: JSON.stringify({ month, category }),
    }),
  copyToNextMonth: (
    month: string,
    opts?: { category?: string; excludeCompleted?: boolean; itemIds?: number[] },
  ) =>
    request<{ ok: boolean; copied: number; nextMonth: string }>(
      '/memo-items/copy-to-next-month',
      {
        method: 'POST',
        body: JSON.stringify({ month, ...opts }),
      },
    ),
  mindTopics: (month: string) =>
    request<MindTopic[]>(`/mind-topics?month=${month}`),
  createMindTopic: (month: string, name: string) =>
    request<MindTopic>('/mind-topics', {
      method: 'POST',
      body: JSON.stringify({ month, name }),
    }),
  updateMindTopic: (id: number, patch: Partial<MindTopic>) =>
    request<MindTopic>(`/mind-topics/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(patch),
    }),
  deleteMindTopic: (id: number) =>
    request<{ ok: boolean }>(`/mind-topics/${id}`, { method: 'DELETE' }),
  createTask: (data: {
    title: string;
    date: string;
    category?: string;
    startTime?: string;
    endTime?: string;
    parentTaskId?: number;
  }) =>
    request<Task>('/tasks', {
      method: 'POST',
      body: JSON.stringify(data),
    }),
  updateTask: (id: number, patch: Partial<Task>) =>
    request<Task>(`/tasks/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(patch),
    }),
  deleteTask: (id: number) =>
    request<{ ok: boolean }>(`/tasks/${id}`, { method: 'DELETE' }),
};
