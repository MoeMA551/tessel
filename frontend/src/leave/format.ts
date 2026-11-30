import type { LeaveStatus, LeaveType } from '../api.ts'

/** "2026-12-21" -> a Date at local midnight (new Date("2026-12-21") would be UTC and can shift a day). */
function parseDay(iso: string): Date {
  const [year, month, day] = iso.split('-').map(Number)
  return new Date(year, month - 1, day)
}

const dayFormat = new Intl.DateTimeFormat('en-GB', { weekday: 'short', day: 'numeric', month: 'short' })
const dayYearFormat = new Intl.DateTimeFormat('en-GB', {
  weekday: 'short',
  day: 'numeric',
  month: 'short',
  year: 'numeric',
})

export function formatDay(iso: string): string {
  return dayYearFormat.format(parseDay(iso))
}

export function formatRange(start: string, end: string): string {
  if (start === end) return formatDay(start)
  return `${dayFormat.format(parseDay(start))} – ${formatDay(end)}`
}

export function daysLabel(days: number): string {
  return `${days} ${days === 1 ? 'day' : 'days'}`
}

/** Today as "YYYY-MM-DD" in the browser's time zone. */
export function todayIso(): string {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

export const TYPE_LABEL: Record<LeaveType, string> = {
  VACATION: 'Vacation',
  UNPAID: 'Unpaid leave',
}

export const STATUS_LABEL: Record<LeaveStatus, string> = {
  PENDING: 'Waiting',
  APPROVED: 'Approved',
  DENIED: 'Denied',
  CANCELLED: 'Cancelled',
}

export const STATUS_COLOR: Record<LeaveStatus, 'warning' | 'success' | 'error' | 'default'> = {
  PENDING: 'warning',
  APPROVED: 'success',
  DENIED: 'error',
  CANCELLED: 'default',
}
