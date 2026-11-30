import { Box, Card, CardContent, Stack, Typography } from '@mui/material'
import type { Balance } from '../api.ts'

const PARTS: { key: keyof Balance; label: string }[] = [
  { key: 'taken', label: 'Taken' },
  { key: 'booked', label: 'Booked' },
  { key: 'pending', label: 'Waiting' },
]

export function BalanceCard({ balance }: { balance: Balance }) {
  return (
    <Card variant="outlined">
      <CardContent>
        <Typography variant="overline" color="text.secondary">
          Vacation {balance.year}
        </Typography>
        <Box sx={{ display: 'flex', alignItems: 'baseline', gap: 1 }}>
          <Typography variant="h3" component="p" aria-label={`${balance.available} days left`}>
            {balance.available}
          </Typography>
          <Typography color="text.secondary">of {balance.total} days left</Typography>
        </Box>
        <Stack direction="row" spacing={3} sx={{ mt: 1.5 }}>
          {PARTS.map((part) => (
            <div key={part.key}>
              <Typography variant="body2" color="text.secondary">
                {part.label}
              </Typography>
              <Typography sx={{ fontWeight: 600 }}>{balance[part.key]}</Typography>
            </div>
          ))}
        </Stack>
      </CardContent>
    </Card>
  )
}
