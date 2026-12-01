import { useState } from 'react'
import { Alert, Box, Button, Card, CardContent, Typography } from '@mui/material'
import { clockIn, clockOut, type Attendance, type ClockResult } from '../api.ts'
import { formatShift, formatTime, minutesLabel, zoneLabel } from './format.ts'
import { getLocation } from './getLocation.ts'

type Props = {
  attendance: Attendance
  onClocked: (message: string) => void
}

/** Big clock in / clock out button with the current status and shift. */
export function ClockCard({ attendance, onClocked }: Props) {
  const [busy, setBusy] = useState<'locating' | 'sending' | null>(null)
  const [error, setError] = useState<string | null>(null)
  const { timeZone } = attendance

  const handleClick = async () => {
    setError(null)
    setBusy('locating')
    const where = await getLocation()
    setBusy('sending')
    try {
      const result = attendance.clockedIn ? await clockOut(where) : await clockIn(where)
      onClocked(describe(result, attendance))
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Something went wrong')
    } finally {
      setBusy(null)
    }
  }

  const shiftLine = attendance.currentShift
    ? `Shift now: ${formatShift(attendance.currentShift, timeZone)}`
    : attendance.nextShift
      ? `Next shift: ${formatShift(attendance.nextShift, timeZone)}`
      : 'No upcoming shifts'

  return (
    <Card variant="outlined">
      <CardContent>
        <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 2, flexWrap: 'wrap' }}>
          <div>
            <Typography variant="overline" color="text.secondary">
              {attendance.siteName} · {zoneLabel(timeZone)}
            </Typography>
            <Typography variant="h5" component="p">
              {attendance.clockedIn && attendance.clockedInSince
                ? `Clocked in since ${formatTime(attendance.clockedInSince, timeZone)}`
                : 'Not clocked in'}
            </Typography>
            <Typography color="text.secondary">{shiftLine}</Typography>
          </div>
          <Button
            variant="contained"
            size="large"
            color={attendance.clockedIn ? 'inherit' : 'primary'}
            disabled={busy !== null}
            onClick={() => void handleClick()}
          >
            {busy === 'locating' ? 'Getting location…' : attendance.clockedIn ? 'Clock out' : 'Clock in'}
          </Button>
        </Box>
        {error && (
          <Alert severity="error" sx={{ mt: 2 }}>
            {error}
          </Alert>
        )}
      </CardContent>
    </Card>
  )
}

function describe(result: ClockResult, attendance: Attendance): string {
  const time = formatTime(result.punch.punchedAt, attendance.timeZone)
  const parts = [result.clockedIn ? `Clocked in at ${time}.` : `Clocked out at ${time}.`]
  if (result.gap?.type === 'LATE') {
    parts.push(`You were ${minutesLabel(result.gap.minutes)} late. Explain it below.`)
  }
  if (result.gap?.type === 'EARLY_LEAVE') {
    parts.push(`That's ${minutesLabel(result.gap.minutes)} before your shift ends. Explain it below.`)
  }
  if (result.punch.locationOk === false) {
    parts.push(`You were outside ${attendance.siteName} (allowed in this demo).`)
  }
  return parts.join(' ')
}
