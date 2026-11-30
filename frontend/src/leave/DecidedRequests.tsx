import {
  Card,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import type { TeamLeaveRequest } from '../api.ts'
import { daysLabel, formatRange, TYPE_LABEL } from './format.ts'
import { StatusChip } from './StatusChip.tsx'

export function DecidedRequests({ requests }: { requests: TeamLeaveRequest[] }) {
  if (requests.length === 0) {
    return <Typography color="text.secondary">No decisions yet.</Typography>
  }
  return (
    <Card variant="outlined">
      <TableContainer>
        <Table aria-label="Decided requests">
          <TableHead>
            <TableRow>
              <TableCell>Person</TableCell>
              <TableCell>Dates</TableCell>
              <TableCell>Type</TableCell>
              <TableCell>Decision</TableCell>
              <TableCell>Reason</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {requests.map((request) => (
              <TableRow key={request.id}>
                <TableCell>{request.employeeName}</TableCell>
                <TableCell>
                  {formatRange(request.startDate, request.endDate)} ({daysLabel(request.days)})
                </TableCell>
                <TableCell>{TYPE_LABEL[request.type]}</TableCell>
                <TableCell>
                  <StatusChip status={request.status} />
                </TableCell>
                <TableCell>{request.decisionReason ?? '—'}</TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </TableContainer>
    </Card>
  )
}
