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
import {
  fetchGapsToReview,
  fetchTeam,
  fetchTeamNow,
  fetchTeamRequests,
  type GapsToReview as GapsToReviewData,
  type Team,
  type TeamLeaveRequest,
  type TeamNow,
} from '../api.ts'
import { GapsToReview } from '../attendance/GapsToReview.tsx'
import { TeamNowTable } from '../attendance/TeamNowTable.tsx'
import { AppShell } from '../components/AppShell.tsx'
import { DecidedRequests } from '../leave/DecidedRequests.tsx'
import { PendingRequests } from '../leave/PendingRequests.tsx'

type Data = {
  team: Team
  pending: TeamLeaveRequest[]
  decided: TeamLeaveRequest[]
  now: TeamNow
  gapsToReview: GapsToReviewData
}
type State = { kind: 'loading' } | { kind: 'loaded'; data: Data } | { kind: 'error' }
type TabId = 'waiting' | 'now' | 'decided' | 'team'

export function ManagerHome() {
  const [state, setState] = useState<State>({ kind: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)
  const [tab, setTab] = useState<TabId>('waiting')
  const [notice, setNotice] = useState<string | null>(null)

  useEffect(() => {
    let ignore = false
    Promise.all([
      fetchTeam(),
      fetchTeamRequests('pending'),
      fetchTeamRequests('decided'),
      fetchTeamNow(),
      fetchGapsToReview(),
    ])
      .then(
        ([team, pending, decided, now, gapsToReview]): State => ({
          kind: 'loaded',
          data: { team, pending, decided, now, gapsToReview },
        }),
      )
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
                  <Badge
                    color="warning"
                    badgeContent={state.data.pending.length + state.data.gapsToReview.gaps.length}
                    sx={{ pr: 1.5 }}
                  >
                    Waiting
                  </Badge>
                }
              />
              <Tab value="now" label="Now" />
              <Tab value="decided" label="Decided" />
              <Tab value="team" label="Team" />
            </Tabs>
          </Box>

          {tab === 'waiting' && (
            <Stack spacing={2}>
              <Typography variant="h6" component="h2">
                Time off
              </Typography>
              <PendingRequests requests={state.data.pending} onDecided={handleDecided} />
              <Typography variant="h6" component="h2" sx={{ pt: 2 }}>
                Clock-in explanations
              </Typography>
              <GapsToReview data={state.data.gapsToReview} onDecided={handleDecided} />
            </Stack>
          )}
          {tab === 'now' && <TeamNowTable now={state.data.now} />}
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
