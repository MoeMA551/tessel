import {
  Card,
  Chip,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import type { MemberNow, TeamNow } from '../api.ts'
import { formatTime, minutesLabel, zoneLabel } from './format.ts'

function statusChip(member: MemberNow, timeZone: string) {
  if (member.state === 'IN') {
    const since = member.since ? ` since ${formatTime(member.since, timeZone)}` : ''
    return <Chip size="small" color="success" variant="outlined" label={`In${since}`} />
  }
  if (member.state === 'LATE') {
    return <Chip size="small" color="error" label={`Late · ${minutesLabel(member.lateMinutes)}`} />
  }
  return <Chip size="small" variant="outlined" label="Out" />
}

/** Who is in, late or out right now. */
export function TeamNowTable({ now }: { now: TeamNow }) {
  const late = now.members.filter((m) => m.state === 'LATE').length
  const inCount = now.members.filter((m) => m.state === 'IN').length

  return (
    <>
      <Typography color="text.secondary">
        {inCount} in · {late} late · times in {zoneLabel(now.timeZone)}
      </Typography>
      <Card variant="outlined">
        <TableContainer>
          <Table aria-label="Who is in now">
            <TableHead>
              <TableRow>
                <TableCell>Name</TableCell>
                <TableCell>Status</TableCell>
                <TableCell>Shift now</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {now.members.map((member) => (
                <TableRow key={member.userId}>
                  <TableCell>{member.fullName}</TableCell>
                  <TableCell>{statusChip(member, now.timeZone)}</TableCell>
                  <TableCell>
                    {member.currentShift
                      ? `${formatTime(member.currentShift.startAt, now.timeZone)}–${formatTime(member.currentShift.endAt, now.timeZone)}`
                      : '—'}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      </Card>
    </>
  )
}
