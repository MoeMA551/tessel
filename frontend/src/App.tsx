import { useEffect, useState } from 'react'
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  CircularProgress,
  Container,
  Stack,
  Typography,
} from '@mui/material'
import { fetchHealth, type Health } from './api.ts'

type State =
  | { kind: 'loading' }
  | { kind: 'loaded'; health: Health }
  | { kind: 'error'; message: string }

async function loadHealth(): Promise<State> {
  try {
    return { kind: 'loaded', health: await fetchHealth() }
  } catch (e) {
    return { kind: 'error', message: e instanceof Error ? e.message : 'Unknown error' }
  }
}

export default function App() {
  const [state, setState] = useState<State>({ kind: 'loading' })

  // First check when the page opens. `ignore` stops a late answer
  // from updating the page after it has gone away.
  useEffect(() => {
    let ignore = false
    void loadHealth().then((next) => {
      if (!ignore) setState(next)
    })
    return () => {
      ignore = true
    }
  }, [])

  const checkAgain = () => {
    setState({ kind: 'loading' })
    void loadHealth().then(setState)
  }

  return (
    <Container maxWidth="sm" sx={{ py: { xs: 4, sm: 8 } }}>
      <Typography variant="h4" component="h1" gutterBottom>
        Tessel
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 3 }}>
        Attendance and leave approvals for shift teams. Sprint 0: skeleton online.
      </Typography>

      <Card variant="outlined">
        <CardContent>
          <Typography variant="h6" component="h2" gutterBottom>
            System status
          </Typography>

          {state.kind === 'loading' && (
            <Box sx={{ display: 'flex', alignItems: 'center', gap: 1.5 }} role="status">
              <CircularProgress size={20} />
              <Typography>Checking the API…</Typography>
            </Box>
          )}

          {state.kind === 'error' && (
            <Alert severity="error">Can't reach the API: {state.message}</Alert>
          )}

          {state.kind === 'loaded' && (
            <Stack spacing={1.5}>
              <Stack direction="row" spacing={1} useFlexGap sx={{ flexWrap: 'wrap' }}>
                <Chip label="API: up" color="success" />
                <Chip
                  label={`Database: ${state.health.database}`}
                  color={state.health.database === 'up' ? 'success' : 'error'}
                />
              </Stack>
              <Typography variant="body2" color="text.secondary">
                Last checked {new Date(state.health.time).toLocaleString()}
              </Typography>
            </Stack>
          )}

          <Button sx={{ mt: 2 }} variant="outlined" onClick={checkAgain}>
            Check again
          </Button>
        </CardContent>
      </Card>
    </Container>
  )
}
