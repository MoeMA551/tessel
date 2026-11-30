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
