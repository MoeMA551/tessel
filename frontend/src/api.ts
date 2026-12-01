export type Role = 'EMPLOYEE' | 'MANAGER'

export type Me = {
  id: number
  fullName: string
  email: string
  role: Role
  teamName: string
}

export type EmployeeHome = {
  fullName: string
  teamName: string
  managerName: string | null
}

export type TeamMember = {
  id: number
  fullName: string
  email: string
}

export type Team = {
  teamName: string
  members: TeamMember[]
}

export class ApiError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

// Spring Security puts a CSRF token in the XSRF-TOKEN cookie.
// We send it back in a header on every request that changes something.
function readCsrfToken(): string | null {
  const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/)
  return match ? decodeURIComponent(match[1]) : null
}

async function ensureCsrfToken(): Promise<string | null> {
  if (!readCsrfToken()) {
    await fetch('/api/health', { credentials: 'same-origin' }) // any response sets the cookie
  }
  return readCsrfToken()
}

async function send(path: string, init: RequestInit = {}): Promise<Response> {
  const method = init.method ?? 'GET'
  const headers = new Headers(init.headers)
  if (method !== 'GET') {
    const token = await ensureCsrfToken()
    if (token) headers.set('X-XSRF-TOKEN', token)
  }
  return fetch(path, { ...init, method, headers, credentials: 'same-origin' })
}

// Errors from the API look like {"error": "a readable sentence"}
async function errorFrom(response: Response): Promise<ApiError> {
  try {
    const body = (await response.json()) as { error?: string }
    if (body?.error) return new ApiError(response.status, body.error)
  } catch {
    // no JSON body
  }
  return new ApiError(response.status, `Something went wrong (${response.status})`)
}

async function getJson<T>(path: string): Promise<T> {
  const response = await send(path)
  if (!response.ok) throw await errorFrom(response)
  return (await response.json()) as T
}

async function postForm<T>(path: string, form: FormData): Promise<T> {
  // no Content-Type header: the browser sets multipart/form-data with the right boundary
  const response = await send(path, { method: 'POST', body: form })
  if (!response.ok) throw await errorFrom(response)
  return (await response.json()) as T
}

async function postJson<T>(path: string, body?: unknown): Promise<T> {
  const response = await send(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  if (!response.ok) throw await errorFrom(response)
  return (await response.json()) as T
}

export async function login(email: string, password: string): Promise<Me> {
  const response = await send('/api/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ username: email, password }),
  })
  if (response.status === 401) throw new ApiError(401, 'Wrong email or password')
  if (!response.ok) throw new ApiError(response.status, 'Login failed, please try again')
  return (await response.json()) as Me
}

export async function logout(): Promise<void> {
  await send('/api/auth/logout', { method: 'POST' })
}

/** The logged-in user, or null if nobody is logged in. */
export async function fetchMe(): Promise<Me | null> {
  const response = await send('/api/auth/me')
  if (response.status === 401) return null
  if (!response.ok) throw new ApiError(response.status, `/api/auth/me returned ${response.status}`)
  return (await response.json()) as Me
}

export const fetchEmployeeHome = () => getJson<EmployeeHome>('/api/employee/home')
export const fetchTeam = () => getJson<Team>('/api/manager/team')

// ---- Time off (Sprint 2) ----

export type LeaveType = 'VACATION' | 'UNPAID'
export type LeaveStatus = 'PENDING' | 'APPROVED' | 'DENIED' | 'CANCELLED'

export type Balance = {
  year: number
  total: number
  taken: number
  booked: number
  pending: number
  available: number
}

export type LeaveRequest = {
  id: number
  type: LeaveType
  startDate: string // "2026-12-21"
  endDate: string
  days: number
  note: string | null
  status: LeaveStatus
  decisionReason: string | null
  decidedAt: string | null
}

export type MyLeave = {
  balance: Balance
  requests: LeaveRequest[]
}

export type TeamLeaveRequest = LeaveRequest & {
  employeeId: number
  employeeName: string
  availableDays: number | null
}

export type NewLeaveRequest = {
  type: LeaveType
  startDate: string
  endDate: string
  note: string
}

export const fetchMyLeave = () => getJson<MyLeave>('/api/employee/leave')

export const fetchWorkingDays = (start: string, end: string) =>
  getJson<{ days: number }>(`/api/employee/leave/days?start=${start}&end=${end}`).then((r) => r.days)

export const createLeaveRequest = (input: NewLeaveRequest) =>
  postJson<LeaveRequest>('/api/employee/leave-requests', input)

export const fetchTeamRequests = (status: 'pending' | 'decided') =>
  getJson<TeamLeaveRequest[]>(`/api/manager/leave-requests?status=${status}`)

export const approveRequest = (id: number, reason?: string) =>
  postJson<LeaveRequest>(`/api/manager/leave-requests/${id}/approve`, reason ? { reason } : undefined)

export const denyRequest = (id: number, reason: string) =>
  postJson<LeaveRequest>(`/api/manager/leave-requests/${id}/deny`, { reason })

// ---- Attendance (Sprint 3) ----
// Times are ISO instants (UTC). timeZone says how to show them: the site's local time.

export type ShiftTime = { id: number; startAt: string; endAt: string }
export type GapType = 'LATE' | 'EARLY_LEAVE' | 'MISSED'
export type GapStatus = 'OPEN' | 'JUSTIFIED' | 'ACCEPTED' | 'REJECTED'

export type Punch = {
  id: number
  type: 'IN' | 'OUT'
  punchedAt: string
  locationOk: boolean | null
}

export type Gap = {
  id: number
  type: GapType
  minutes: number
  status: GapStatus
  createdAt: string
  shift: ShiftTime | null
  reason: string | null
  fileName: string | null
  reviewReason: string | null
}

export type Attendance = {
  siteName: string
  timeZone: string
  clockedIn: boolean
  clockedInSince: string | null
  currentShift: ShiftTime | null
  nextShift: ShiftTime | null
  recentPunches: Punch[]
  gaps: Gap[]
}

export type ClockResult = {
  clockedIn: boolean
  punch: Punch
  shift: ShiftTime | null
  gap: Gap | null
}

export type Coordinates = { latitude: number; longitude: number }

export type MemberNow = {
  userId: number
  fullName: string
  state: 'IN' | 'LATE' | 'OUT'
  since: string | null
  currentShift: ShiftTime | null
  lateMinutes: number
}

export type TeamNow = { timeZone: string; members: MemberNow[] }

export type TeamGap = {
  id: number
  employeeId: number
  employeeName: string
  type: GapType
  minutes: number
  status: GapStatus
  shift: ShiftTime | null
  reason: string | null
  fileName: string | null
  justifiedAt: string | null
}

export type GapsToReview = { timeZone: string; gaps: TeamGap[] }

export const fetchAttendance = () => getJson<Attendance>('/api/employee/attendance')

export const clockIn = (where: Coordinates | null) => postJson<ClockResult>('/api/employee/clock-in', where ?? {})

export const clockOut = (where: Coordinates | null) => postJson<ClockResult>('/api/employee/clock-out', where ?? {})

export function justifyGap(id: number, reason: string, file: File | null) {
  const form = new FormData()
  form.append('reason', reason)
  if (file) form.append('file', file)
  return postForm<Gap>(`/api/employee/gaps/${id}/justify`, form)
}

export const employeeFileUrl = (gapId: number) => `/api/employee/gaps/${gapId}/file`
export const managerFileUrl = (gapId: number) => `/api/manager/gaps/${gapId}/file`

export const fetchTeamNow = () => getJson<TeamNow>('/api/manager/attendance/now')
export const fetchGapsToReview = () => getJson<GapsToReview>('/api/manager/gaps/to-review')
export const acceptGap = (id: number) => postJson<Gap>(`/api/manager/gaps/${id}/accept`)
export const rejectGap = (id: number, reason: string) => postJson<Gap>(`/api/manager/gaps/${id}/reject`, { reason })
