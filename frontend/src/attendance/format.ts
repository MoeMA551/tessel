import type { GapStatus, GapType, ShiftTime } from '../api.ts'

// Shift times are shown in the site's time zone (e.g. Berlin), wherever the viewer is.

export function formatTime(iso: string, timeZone: string): string {
  return new Intl.DateTimeFormat('en-GB', { timeZone, hour: '2-digit', minute: '2-digit' }).format(new Date(iso))
}

export function formatDayTime(iso: string, timeZone: string): string {
  return new Intl.DateTimeFormat('en-GB', {
    timeZone,
    weekday: 'short',
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(iso))
}

/** "Mon 7 Dec, 07:00–15:00" */
export function formatShift(shift: ShiftTime, timeZone: string): string {
  return `${formatDayTime(shift.startAt, timeZone)}–${formatTime(shift.endAt, timeZone)}`
}

/** "Europe/Berlin" -> "Berlin time" */
export function zoneLabel(timeZone: string): string {
  return `${timeZone.split('/').pop()?.replace(/_/g, ' ') ?? timeZone} time`
}

/** 20 -> "20 min", 80 -> "1 h 20 min", 480 -> "8 h" */
export function minutesLabel(minutes: number): string {
  const h = Math.floor(minutes / 60)
  const m = minutes % 60
  if (h === 0) return `${m} min`
  return m === 0 ? `${h} h` : `${h} h ${m} min`
}

export const GAP_TYPE_LABEL: Record<GapType, string> = {
  LATE: 'Late',
  EARLY_LEAVE: 'Left early',
  MISSED: 'Missed shift',
}

export const GAP_STATUS_LABEL: Record<GapStatus, string> = {
  OPEN: 'Needs explanation',
  JUSTIFIED: 'Waiting for manager',
  ACCEPTED: 'Accepted',
  REJECTED: 'Rejected',
}

export const GAP_STATUS_COLOR: Record<GapStatus, 'error' | 'warning' | 'success' | 'default'> = {
  OPEN: 'error',
  JUSTIFIED: 'warning',
  ACCEPTED: 'success',
  REJECTED: 'default',
}
