import { useState, type ChangeEvent } from 'react'
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import { justifyGap, type Gap } from '../api.ts'
import { formatShift, GAP_TYPE_LABEL, minutesLabel } from './format.ts'

const MAX_BYTES = 2 * 1024 * 1024
const ACCEPT = '.pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png'

type Props = {
  gap: Gap | null
  timeZone: string
  onClose: () => void
  onDone: () => void
}

/** The employee explains a gap, optionally attaching a doctor's note, a delay notice... */
export function JustifyDialog({ gap, timeZone, onClose, onDone }: Props) {
  const [reason, setReason] = useState('')
  const [file, setFile] = useState<File | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const reset = () => {
    setReason('')
    setFile(null)
    setError(null)
    setBusy(false)
  }

  const close = () => {
    reset()
    onClose()
  }

  const handleFile = (event: ChangeEvent<HTMLInputElement>) => {
    const chosen = event.target.files?.[0] ?? null
    if (chosen && chosen.size > MAX_BYTES) {
      setError('The file is larger than 2 MB')
      setFile(null)
      return
    }
    setError(null)
    setFile(chosen)
  }

  const send = async () => {
    if (!gap) return
    setBusy(true)
    setError(null)
    try {
      await justifyGap(gap.id, reason, file)
      reset()
      onDone()
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Could not send')
      setBusy(false)
    }
  }

  return (
    <Dialog open={gap !== null} onClose={close} fullWidth maxWidth="xs">
      <DialogTitle>Explain what happened</DialogTitle>
      <DialogContent>
        {gap && (
          <Stack spacing={2} sx={{ pt: 1 }}>
            <Typography color="text.secondary">
              {GAP_TYPE_LABEL[gap.type]} · {minutesLabel(gap.minutes)}
              {gap.shift && ` · shift ${formatShift(gap.shift, timeZone)}`}
            </Typography>
            {error && <Alert severity="error">{error}</Alert>}
            <TextField
              label="What happened?"
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              multiline
              minRows={3}
              required
              fullWidth
              slotProps={{ htmlInput: { maxLength: 500 } }}
            />
            <div>
              <Button component="label" variant="outlined">
                {file ? 'Change file' : 'Attach a file'}
                <input hidden type="file" accept={ACCEPT} onChange={handleFile} aria-label="Attachment" />
              </Button>
              <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
                {file ? `${file.name} (${Math.ceil(file.size / 1024)} KB)` : 'Optional: PDF, JPG or PNG, up to 2 MB'}
              </Typography>
            </div>
          </Stack>
        )}
      </DialogContent>
      <DialogActions sx={{ px: 3, pb: 2 }}>
        <Button onClick={close}>Cancel</Button>
        <Button variant="contained" disabled={busy || !reason.trim()} onClick={() => void send()}>
          Send explanation
        </Button>
      </DialogActions>
    </Dialog>
  )
}
