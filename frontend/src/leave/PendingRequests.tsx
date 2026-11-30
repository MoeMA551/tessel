import { useState } from 'react'
import {
  Alert,
  Button,
  Card,
  CardActions,
  CardContent,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import { approveRequest, denyRequest, type TeamLeaveRequest } from '../api.ts'
import { daysLabel, formatRange, TYPE_LABEL } from './format.ts'

type Props = {
  requests: TeamLeaveRequest[]
  onDecided: (message: string) => void
}

/** The manager's inbox: one card per waiting request, with Approve and Deny. */
export function PendingRequests({ requests, onDecided }: Props) {
  const [busyId, setBusyId] = useState<number | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [denying, setDenying] = useState<TeamLeaveRequest | null>(null)
  const [reason, setReason] = useState('')

  const approve = async (request: TeamLeaveRequest) => {
    setBusyId(request.id)
    setError(null)
    try {
      await approveRequest(request.id)
      onDecided(`Approved ${request.employeeName}'s time off.`)
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Could not approve')
    } finally {
      setBusyId(null)
    }
  }

  const confirmDeny = async () => {
    if (!denying) return
    setBusyId(denying.id)
    setError(null)
    try {
      await denyRequest(denying.id, reason)
      onDecided(`Denied ${denying.employeeName}'s time off.`)
      setDenying(null)
      setReason('')
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Could not deny')
    } finally {
      setBusyId(null)
    }
  }

  if (requests.length === 0) {
    return <Typography color="text.secondary">Nothing waiting. New requests from your team will show up here.</Typography>
  }

  return (
    <Stack spacing={2}>
      {error && <Alert severity="error">{error}</Alert>}
      {requests.map((request) => (
        <Card key={request.id} variant="outlined">
          <CardContent>
            <Typography variant="h6" component="h3">
              {request.employeeName}
            </Typography>
            <Typography sx={{ fontWeight: 600 }}>{formatRange(request.startDate, request.endDate)}</Typography>
            <Typography color="text.secondary">
              {TYPE_LABEL[request.type]} · {daysLabel(request.days)}
              {request.availableDays !== null && ` · ${daysLabel(request.availableDays)} left before this`}
            </Typography>
            {request.note && <Typography sx={{ mt: 1 }}>“{request.note}”</Typography>}
          </CardContent>
          <CardActions sx={{ px: 2, pb: 2 }}>
            <Button
              variant="contained"
              color="success"
              disabled={busyId !== null}
              onClick={() => void approve(request)}
            >
              Approve
            </Button>
            <Button color="error" disabled={busyId !== null} onClick={() => setDenying(request)}>
              Deny
            </Button>
          </CardActions>
        </Card>
      ))}

      <Dialog open={denying !== null} onClose={() => setDenying(null)} fullWidth maxWidth="xs">
        <DialogTitle>Deny {denying?.employeeName}'s request?</DialogTitle>
        <DialogContent>
          <TextField
            label="Reason (they will see this)"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            multiline
            minRows={2}
            fullWidth
            required
            sx={{ mt: 1 }}
            slotProps={{ htmlInput: { maxLength: 500 } }}
          />
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setDenying(null)}>Cancel</Button>
          <Button
            variant="contained"
            color="error"
            disabled={!reason.trim() || busyId !== null}
            onClick={() => void confirmDeny()}
          >
            Deny request
          </Button>
        </DialogActions>
      </Dialog>
    </Stack>
  )
}
