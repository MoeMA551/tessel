import { createTheme } from '@mui/material'

// Follows the Tessel case study: Noto Serif for titles, Noto Sans for text,
// red = error, green = success, orange = AI and next actions.
export const theme = createTheme({
  palette: {
    error: { main: '#c62828' },
    success: { main: '#2e7d32' },
    warning: { main: '#e65100' },
  },
  typography: {
    fontFamily: '"Noto Sans", system-ui, -apple-system, "Segoe UI", sans-serif',
    h1: { fontFamily: '"Noto Serif", Georgia, serif' },
    h2: { fontFamily: '"Noto Serif", Georgia, serif' },
    h3: { fontFamily: '"Noto Serif", Georgia, serif' },
    h4: { fontFamily: '"Noto Serif", Georgia, serif', fontWeight: 600 },
  },
})
