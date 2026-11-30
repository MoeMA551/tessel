import { useEffect, useState, type FormEvent } from 'react'
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Stack,
  TextField,
  ToggleButton,
  ToggleButtonGroup,
  Typography,
} from '@mui/material'
import { createLeaveRequest, fetchWorkingDays, type LeaveType } from '../api.ts'
import { daysLabel, todayIso } from './format.ts'

type Props = {
  open: boolean
  available: number
  onClose: () => void
  onCreated: () => void
}

type Preview = { key: string; days: number | null }

/** Form to ask for time off. Shows how many working days the dates cost before sending. */
export function RequestDialog({ open, available, onClose, onCreated }: Props) {
  const [type, setType] = useState<LeaveType>('VACATION')
  const [startDate, setStartDate] = useState('')
  const [endDate, setEndDate] = useState('')
  const [note, setNote] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [preview, setPreview] = useState<Preview | null>(null)

  const rangeKey = startDate && endDate && endDate >= startDate ? `${startDate}/${endDate}` : null

  // Ask the server how many working days the range costs (it knows the public holidays)
  useEffect(() => {
    if (!rangeKey) return
    let ignore = false
    const [start, end] = rangeKey.split('/')
    fetchWorkingDays(start, end)
      .then((days) => days)
      .catch(() => null)
      .then((days) => {
        if (!ignore) setPreview({ key: rangeKey, days })
      })
    return () => {
      ignore = true
    }
  }, [rangeKey])

  const days = preview && preview.key === rangeKey ? preview.days : null
  const tooMany = type === 'VACATION' && days !== null && days > available

  const reset = () => {
    setType('VACATION')
    setStartDate('')
    setEndDate('')
    setNote('')
    setError(null)
    setBusy(false)
  }

  const close = () => {
    reset()
    onClose()
  }

  const handleStartChange = (value: string) => {
    setStartDate(value)
    if (!endDate || endDate < value) setEndDate(value)
  }

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await createLeaveRequest({ type, startDate, endDate, note })
      reset()
      onCreated()
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Could not send the request')
      setBusy(false)
    }
  }

  return (
    <Dialog open={open} onClose={close} fullWidth maxWidth="xs">
      <form onSubmit={(e) => void handleSubmit(e)} noValidate>
        <DialogTitle>Ask for time off</DialogTitle>
        <DialogContent>
          <Stack spacing={2.5} sx={{ pt: 1 }}>
            {error && <Alert severity="error">{error}</Alert>}

            <ToggleButtonGroup
              exclusive
              fullWidth
              size="small"
              value={type}
              onChange={(_, value: LeaveType | null) => value && setType(value)}
              aria-label="Type of time off"
            >
              <ToggleButton value="VACATION">Vacation</ToggleButton>
              <ToggleButton value="UNPAID">Unpaid leave</ToggleButton>
            </ToggleButtonGroup>

            <Stack direction="row" spacing={1.5}>
              <TextField
                label="First day"
                type="date"
                value={startDate}
                onChange={(e) => handleStartChange(e.target.value)}
                required
                fullWidth
                slotProps={{ inputLabel: { shrink: true }, htmlInput: { min: todayIso() } }}
              />
              <TextField
                label="Last day"
                type="date"
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
                required
                fullWidth
                slotProps={{ inputLabel: { shrink: true }, htmlInput: { min: startDate || todayIso() } }}
              />
            </Stack>

            {days !== null && (
              <Typography color={tooMany || days === 0 ? 'error' : 'text.secondary'} role="status">
                {days === 0
                  ? 'These dates are all weekends or public holidays.'
                  : `${daysLabel(days)} off` +
                    (type === 'VACATION' ? ` · you have ${daysLabel(available)} left` : ' · not taken from your vacation')}
              </Typography>
            )}

            <TextField
              label="Note for your manager (optional)"
              value={note}
              onChange={(e) => setNote(e.target.value)}
              multiline
              minRows={2}
              slotProps={{ htmlInput: { maxLength: 500 } }}
            />
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={close}>Cancel</Button>
          <Button
            type="submit"
            variant="contained"
            disabled={busy || !rangeKey || days === 0 || tooMany}
          >
            Send request
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
