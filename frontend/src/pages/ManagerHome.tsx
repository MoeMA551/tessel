import { useEffect, useState } from 'react'
import {
  Alert,
  Badge,
  Box,
  Card,
  CircularProgress,
  Stack,
  Tab,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Tabs,
  Typography,
} from '@mui/material'
import { fetchTeam, fetchTeamRequests, type Team, type TeamLeaveRequest } from '../api.ts'
import { AppShell } from '../components/AppShell.tsx'
import { DecidedRequests } from '../leave/DecidedRequests.tsx'
import { PendingRequests } from '../leave/PendingRequests.tsx'

type Data = { team: Team; pending: TeamLeaveRequest[]; decided: TeamLeaveRequest[] }
type State = { kind: 'loading' } | { kind: 'loaded'; data: Data } | { kind: 'error' }
type TabId = 'waiting' | 'decided' | 'team'

export function ManagerHome() {
  const [state, setState] = useState<State>({ kind: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)
  const [tab, setTab] = useState<TabId>('waiting')
  const [notice, setNotice] = useState<string | null>(null)

  useEffect(() => {
    let ignore = false
    Promise.all([fetchTeam(), fetchTeamRequests('pending'), fetchTeamRequests('decided')])
      .then(([team, pending, decided]): State => ({ kind: 'loaded', data: { team, pending, decided } }))
      .catch((): State => ({ kind: 'error' }))
      .then((next) => {
        if (!ignore) setState(next)
      })
    return () => {
      ignore = true
    }
  }, [reloadKey])

  const handleDecided = (message: string) => {
    setNotice(message)
    setReloadKey((k) => k + 1)
  }

  return (
    <AppShell>
      {state.kind === 'loading' && <CircularProgress aria-label="Loading" />}
      {state.kind === 'error' && <Alert severity="error">Couldn't load your team. Try again.</Alert>}
      {state.kind === 'loaded' && (
        <Stack spacing={3}>
          <div>
            <Typography variant="h4" component="h1">
              {state.data.team.teamName} team
            </Typography>
            <Typography color="text.secondary">
              {state.data.team.members.length} {state.data.team.members.length === 1 ? 'person' : 'people'}
            </Typography>
          </div>

          {notice && (
            <Alert severity="success" onClose={() => setNotice(null)}>
              {notice}
            </Alert>
          )}

          <Box sx={{ borderBottom: 1, borderColor: 'divider' }}>
            <Tabs value={tab} onChange={(_, value: TabId) => setTab(value)} aria-label="Manager sections">
              <Tab
                value="waiting"
                label={
                  <Badge color="warning" badgeContent={state.data.pending.length} sx={{ pr: 1.5 }}>
                    Waiting
                  </Badge>
                }
              />
              <Tab value="decided" label="Decided" />
              <Tab value="team" label="Team" />
            </Tabs>
          </Box>

          {tab === 'waiting' && <PendingRequests requests={state.data.pending} onDecided={handleDecided} />}
          {tab === 'decided' && <DecidedRequests requests={state.data.decided} />}
          {tab === 'team' && (
            <Card variant="outlined">
              <TableContainer>
                <Table aria-label="Team members">
                  <TableHead>
                    <TableRow>
                      <TableCell>Name</TableCell>
                      <TableCell>Email</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {state.data.team.members.map((member) => (
                      <TableRow key={member.id}>
                        <TableCell>{member.fullName}</TableCell>
                        <TableCell>{member.email}</TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </TableContainer>
            </Card>
          )}
        </Stack>
      )}
    </AppShell>
  )
}
