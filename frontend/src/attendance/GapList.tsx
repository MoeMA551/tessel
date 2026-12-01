import { useState } from 'react'
import { Button, Card, CardContent, Chip, Divider, Link, Stack, Typography } from '@mui/material'
import { employeeFileUrl, type Gap } from '../api.ts'
import { formatShift, GAP_STATUS_COLOR, GAP_STATUS_LABEL, GAP_TYPE_LABEL, minutesLabel } from './format.ts'
import { JustifyDialog } from './JustifyDialog.tsx'

type Props = {
  gaps: Gap[]
  timeZone: string
  onExplained: () => void
}

/** The employee's late / early / missed clock-ins from the last 30 days. */
export function GapList({ gaps, timeZone, onExplained }: Props) {
  const [explaining, setExplaining] = useState<Gap | null>(null)
  const open = gaps.filter((g) => g.status === 'OPEN').length

  return (
    <Card variant="outlined">
      <CardContent>
        <Typography variant="overline" color="text.secondary">
          Clock-in issues{open > 0 ? ` · ${open} to explain` : ''}
        </Typography>
        {gaps.length === 0 ? (
          <Typography color="text.secondary" sx={{ mt: 1 }}>
            No issues in the last 30 days.
          </Typography>
        ) : (
          <Stack divider={<Divider flexItem />} spacing={1.5} sx={{ mt: 1 }}>
            {gaps.map((gap) => (
              <Stack key={gap.id} spacing={0.5}>
                <Stack direction="row" spacing={1} sx={{ alignItems: 'center', flexWrap: 'wrap' }} useFlexGap>
                  <Typography sx={{ fontWeight: 600 }}>
                    {GAP_TYPE_LABEL[gap.type]} · {minutesLabel(gap.minutes)}
                  </Typography>
                  <Chip
                    size="small"
                    variant="outlined"
                    label={GAP_STATUS_LABEL[gap.status]}
                    color={GAP_STATUS_COLOR[gap.status]}
                  />
                </Stack>
                {gap.shift && (
                  <Typography variant="body2" color="text.secondary">
                    Shift {formatShift(gap.shift, timeZone)}
                  </Typography>
                )}
                {gap.reason && <Typography variant="body2">“{gap.reason}”</Typography>}
                {gap.fileName && (
                  <Link variant="body2" href={employeeFileUrl(gap.id)}>
                    {gap.fileName}
                  </Link>
                )}
                {gap.reviewReason && <Typography variant="body2">Manager's note: {gap.reviewReason}</Typography>}
                {gap.status === 'OPEN' && (
                  <div>
                    <Button size="small" variant="outlined" onClick={() => setExplaining(gap)}>
                      Explain
                    </Button>
                  </div>
                )}
              </Stack>
            ))}
          </Stack>
        )}
      </CardContent>
      <JustifyDialog
        gap={explaining}
        timeZone={timeZone}
        onClose={() => setExplaining(null)}
        onDone={() => {
          setExplaining(null)
          onExplained()
        }}
      />
    </Card>
  )
}
