import { Navigate, Route, Routes } from 'react-router'
import { Box, CircularProgress } from '@mui/material'
import { homePath } from './auth/authContext.ts'
import { RequireRole } from './auth/RequireRole.tsx'
import { useAuth } from './auth/useAuth.ts'
import { EmployeeHome } from './pages/EmployeeHome.tsx'
import { LoginPage } from './pages/LoginPage.tsx'
import { ManagerHome } from './pages/ManagerHome.tsx'

export default function App() {
  const { user, loading } = useAuth()

  if (loading) {
    return (
      <Box sx={{ display: 'grid', placeItems: 'center', minHeight: '100vh' }}>
        <CircularProgress aria-label="Loading" />
      </Box>
    )
  }

  const home = user ? homePath(user.role) : '/login'

  return (
    <Routes>
      <Route path="/login" element={user ? <Navigate to={home} replace /> : <LoginPage />} />
      <Route
        path="/employee"
        element={
          <RequireRole role="EMPLOYEE">
            <EmployeeHome />
          </RequireRole>
        }
      />
      <Route
        path="/manager"
        element={
          <RequireRole role="MANAGER">
            <ManagerHome />
          </RequireRole>
        }
      />
      <Route path="*" element={<Navigate to={home} replace />} />
    </Routes>
  )
}
