import { Card, CardContent, Divider, Stack, Typography } from '@mui/material'
import type { LeaveRequest } from '../api.ts'
import { daysLabel, formatRange, TYPE_LABEL } from './format.ts'
import { StatusChip } from './StatusChip.tsx'

export function MyRequests({ requests }: { requests: LeaveRequest[] }) {
  return (
    <Card variant="outlined">
      <CardContent>
        <Typography variant="overline" color="text.secondary">
          My requests
        </Typography>
        {requests.length === 0 ? (
          <Typography color="text.secondary" sx={{ mt: 1 }}>
            No requests yet. Ask for time off and it will show up here.
          </Typography>
        ) : (
          <Stack divider={<Divider flexItem />} spacing={1.5} sx={{ mt: 1 }}>
            {requests.map((request) => (
              <Stack key={request.id} spacing={0.5}>
                <Stack direction="row" spacing={1} sx={{ alignItems: 'center', flexWrap: 'wrap' }} useFlexGap>
                  <Typography sx={{ fontWeight: 600 }}>{formatRange(request.startDate, request.endDate)}</Typography>
                  <StatusChip status={request.status} />
                </Stack>
                <Typography variant="body2" color="text.secondary">
                  {TYPE_LABEL[request.type]} · {daysLabel(request.days)}
                  {request.note ? ` · “${request.note}”` : ''}
                </Typography>
                {request.decisionReason && (
                  <Typography variant="body2">Manager's note: {request.decisionReason}</Typography>
                )}
              </Stack>
            ))}
          </Stack>
        )}
      </CardContent>
    </Card>
  )
}
