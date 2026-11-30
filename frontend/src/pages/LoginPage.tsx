import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Container,
  Divider,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import { homePath } from '../auth/authContext.ts'
import { useAuth } from '../auth/useAuth.ts'

const DEMO_PASSWORD = 'demo1234'
const DEMO_ACCOUNTS = [
  { label: 'Manager — Aiko Tanaka', email: 'aiko.tanaka@example.com' },
  { label: 'Employee — Kenji Sato', email: 'kenji.sato@example.com' },
]

export function LoginPage() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const signIn = async (signInEmail: string, signInPassword: string) => {
    setBusy(true)
    setError(null)
    try {
      const me = await login(signInEmail, signInPassword)
      navigate(homePath(me.role), { replace: true })
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Login failed, please try again')
      setBusy(false)
    }
  }

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault()
    void signIn(email, password)
  }

  return (
    <Container maxWidth="xs" sx={{ py: { xs: 4, sm: 8 } }}>
      <Typography variant="h4" component="h1" gutterBottom>
        Tessel
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 3 }}>
        Sign in to your account
      </Typography>

      <Card variant="outlined">
        <CardContent>
          <Box component="form" onSubmit={handleSubmit} noValidate>
            <Stack spacing={2}>
              {error && <Alert severity="error">{error}</Alert>}
              <TextField
                label="Email"
                type="email"
                autoComplete="username"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
                fullWidth
              />
              <TextField
                label="Password"
                type="password"
                autoComplete="current-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                required
                fullWidth
              />
              <Button type="submit" variant="contained" size="large" disabled={busy || !email || !password}>
                Sign in
              </Button>
            </Stack>
          </Box>

          <Divider sx={{ my: 3 }}>Demo accounts</Divider>
          <Stack spacing={1}>
            {DEMO_ACCOUNTS.map((account) => (
              <Button
                key={account.email}
                variant="outlined"
                disabled={busy}
                onClick={() => void signIn(account.email, DEMO_PASSWORD)}
              >
                {account.label}
              </Button>
            ))}
            <Typography variant="body2" color="text.secondary" align="center">
              All demo accounts use the password {DEMO_PASSWORD}. The people are made up.
            </Typography>
          </Stack>
        </CardContent>
      </Card>
    </Container>
  )
}
