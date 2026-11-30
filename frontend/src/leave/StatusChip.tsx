import { Chip } from '@mui/material'
import type { LeaveStatus } from '../api.ts'
import { STATUS_COLOR, STATUS_LABEL } from './format.ts'

/** Colour plus a word, so the status never depends on colour alone. */
export function StatusChip({ status }: { status: LeaveStatus }) {
  return <Chip size="small" label={STATUS_LABEL[status]} color={STATUS_COLOR[status]} variant="outlined" />
}
