export type Health = {
  status: 'ok' | 'degraded'
  database: 'up' | 'down'
  time: string
}

// In development Vite forwards /api to the Spring Boot app (see vite.config.ts).
// In production Spring Boot serves this React app itself, so the same path works.
export async function fetchHealth(): Promise<Health> {
  const response = await fetch('/api/health')
  // 503 still has a JSON body that says the database is down
  if (!response.ok && response.status !== 503) {
    throw new Error(`API returned ${response.status}`)
  }
  return (await response.json()) as Health
}
