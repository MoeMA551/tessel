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
  Link,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import { acceptGap, managerFileUrl, rejectGap, type GapsToReview as GapsToReviewData, type TeamGap } from '../api.ts'
import { formatShift, GAP_TYPE_LABEL, minutesLabel } from './format.ts'

type Props = {
  data: GapsToReviewData
  onDecided: (message: string) => void
}

/** Explanations from the team, waiting for the manager to accept or reject. */
export function GapsToReview({ data, onDecided }: Props) {
  const [busyId, setBusyId] = useState<number | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [rejecting, setRejecting] = useState<TeamGap | null>(null)
  const [reason, setReason] = useState('')

  const accept = async (gap: TeamGap) => {
    setBusyId(gap.id)
    setError(null)
    try {
      await acceptGap(gap.id)
      onDecided(`Accepted ${gap.employeeName}'s explanation.`)
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Could not accept')
    } finally {
      setBusyId(null)
    }
  }

  const confirmReject = async () => {
    if (!rejecting) return
    setBusyId(rejecting.id)
    setError(null)
    try {
      await rejectGap(rejecting.id, reason)
      onDecided(`Rejected ${rejecting.employeeName}'s explanation.`)
      setRejecting(null)
      setReason('')
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Could not reject')
    } finally {
      setBusyId(null)
    }
  }

  if (data.gaps.length === 0) {
    return <Typography color="text.secondary">No explanations waiting.</Typography>
  }

  return (
    <Stack spacing={2}>
      {error && <Alert severity="error">{error}</Alert>}
      {data.gaps.map((gap) => (
        <Card key={gap.id} variant="outlined">
          <CardContent>
            <Typography variant="h6" component="h3">
              {gap.employeeName}
            </Typography>
            <Typography sx={{ fontWeight: 600 }}>
              {GAP_TYPE_LABEL[gap.type]} · {minutesLabel(gap.minutes)}
            </Typography>
            {gap.shift && (
              <Typography color="text.secondary">Shift {formatShift(gap.shift, data.timeZone)}</Typography>
            )}
            {gap.reason && <Typography sx={{ mt: 1 }}>“{gap.reason}”</Typography>}
            {gap.fileName && (
              <Link href={managerFileUrl(gap.id)} sx={{ display: 'inline-block', mt: 1 }}>
                Download {gap.fileName}
              </Link>
            )}
          </CardContent>
          <CardActions sx={{ px: 2, pb: 2 }}>
            <Button variant="contained" color="success" disabled={busyId !== null} onClick={() => void accept(gap)}>
              Accept
            </Button>
            <Button color="error" disabled={busyId !== null} onClick={() => setRejecting(gap)}>
              Reject
            </Button>
          </CardActions>
        </Card>
      ))}

      <Dialog open={rejecting !== null} onClose={() => setRejecting(null)} fullWidth maxWidth="xs">
        <DialogTitle>Reject {rejecting?.employeeName}'s explanation?</DialogTitle>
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
          <Button onClick={() => setRejecting(null)}>Cancel</Button>
          <Button
            variant="contained"
            color="error"
            disabled={!reason.trim() || busyId !== null}
            onClick={() => void confirmReject()}
          >
            Reject explanation
          </Button>
        </DialogActions>
      </Dialog>
    </Stack>
  )
}
