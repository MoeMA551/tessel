import type { ReactNode } from 'react'
import { useNavigate } from 'react-router'
import { AppBar, Box, Button, Chip, Container, Toolbar, Typography } from '@mui/material'
import { useAuth } from '../auth/useAuth.ts'

/** Top bar with the user's name, role and a logout button. */
export function AppShell({ children }: { children: ReactNode }) {
  const { user, logout } = useAuth()
  const navigate = useNavigate()

  const handleLogout = async () => {
    await logout()
    navigate('/login', { replace: true })
  }

  return (
    <>
      <AppBar position="static" color="inherit" elevation={0} sx={{ borderBottom: 1, borderColor: 'divider' }}>
        <Toolbar sx={{ gap: 1.5 }}>
          <Typography variant="h6" component="span" sx={{ fontFamily: '"Noto Serif", Georgia, serif', flexGrow: 1 }}>
            Tessel
          </Typography>
          {user && (
            <Box sx={{ display: { xs: 'none', sm: 'flex' }, alignItems: 'center', gap: 1 }}>
              <Typography variant="body2">{user.fullName}</Typography>
              <Chip size="small" label={user.role === 'MANAGER' ? 'Manager' : 'Employee'} />
            </Box>
          )}
          <Button onClick={() => void handleLogout()}>Log out</Button>
        </Toolbar>
      </AppBar>
      <Container maxWidth="md" sx={{ py: { xs: 3, sm: 5 } }}>
        {children}
      </Container>
    </>
  )
}
