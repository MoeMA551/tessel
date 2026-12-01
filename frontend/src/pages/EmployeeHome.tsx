import { useEffect, useState } from 'react'
import { Alert, Box, Button, Card, CardContent, CircularProgress, Stack, Typography } from '@mui/material'
import {
  fetchAttendance,
  fetchEmployeeHome,
  fetchMyLeave,
  type Attendance,
  type EmployeeHome as EmployeeHomeData,
  type MyLeave,
} from '../api.ts'
import { ClockCard } from '../attendance/ClockCard.tsx'
import { GapList } from '../attendance/GapList.tsx'
import { AppShell } from '../components/AppShell.tsx'
import { BalanceCard } from '../leave/BalanceCard.tsx'
import { MyRequests } from '../leave/MyRequests.tsx'
import { RequestDialog } from '../leave/RequestDialog.tsx'

type State =
  | { kind: 'loading' }
  | { kind: 'loaded'; home: EmployeeHomeData; leave: MyLeave; attendance: Attendance }
  | { kind: 'error' }

export function EmployeeHome() {
  const [state, setState] = useState<State>({ kind: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)
  const [dialogOpen, setDialogOpen] = useState(false)
  const [notice, setNotice] = useState<string | null>(null)

  useEffect(() => {
    let ignore = false
    Promise.all([fetchEmployeeHome(), fetchMyLeave(), fetchAttendance()])
      .then(([home, leave, attendance]): State => ({ kind: 'loaded', home, leave, attendance }))
      .catch((): State => ({ kind: 'error' }))
      .then((next) => {
        if (!ignore) setState(next)
      })
    return () => {
      ignore = true
    }
  }, [reloadKey])

  const reloadWith = (message: string) => {
    setNotice(message)
    setReloadKey((k) => k + 1)
  }

  const handleCreated = () => {
    setDialogOpen(false)
    reloadWith(
      `Request sent. ${state.kind === 'loaded' && state.home.managerName ? state.home.managerName : 'Your manager'} will see it in their inbox.`,
    )
  }

  return (
    <AppShell>
      {state.kind === 'loading' && <CircularProgress aria-label="Loading" />}
      {state.kind === 'error' && <Alert severity="error">Couldn't load your home page. Try again.</Alert>}
      {state.kind === 'loaded' && (
        <Stack spacing={3}>
          <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 2, flexWrap: 'wrap' }}>
            <Typography variant="h4" component="h1">
              Hi, {state.home.fullName.split(' ')[0]}
            </Typography>
            <Button variant="contained" onClick={() => setDialogOpen(true)}>
              Ask for time off
            </Button>
          </Box>

          {notice && (
            <Alert severity="success" onClose={() => setNotice(null)}>
              {notice}
            </Alert>
          )}

          <ClockCard attendance={state.attendance} onClocked={reloadWith} />

          <Box sx={{ display: 'grid', gap: 2, gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr' } }}>
            <BalanceCard balance={state.leave.balance} />
            <Card variant="outlined">
              <CardContent>
                <Typography variant="overline" color="text.secondary">
                  Your team
                </Typography>
                <Typography variant="h6">{state.home.teamName}</Typography>
                {state.home.managerName && (
                  <Typography color="text.secondary">Manager: {state.home.managerName}</Typography>
                )}
              </CardContent>
            </Card>
          </Box>

          <GapList
            gaps={state.attendance.gaps}
            timeZone={state.attendance.timeZone}
            onExplained={() => reloadWith('Explanation sent to your manager.')}
          />

          <MyRequests requests={state.leave.requests} />

          <RequestDialog
            open={dialogOpen}
            available={state.leave.balance.available}
            onClose={() => setDialogOpen(false)}
            onCreated={handleCreated}
          />
        </Stack>
      )}
    </AppShell>
  )
}
