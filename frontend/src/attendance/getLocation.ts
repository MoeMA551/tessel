import type { Coordinates } from '../api.ts'

/**
 * Asks the browser where the person is. Resolves null if location is off, refused or slow,
 * so clocking in never gets stuck. (The server decides whether a missing location is allowed.)
 */
export function getLocation(timeoutMs = 8000): Promise<Coordinates | null> {
  if (typeof navigator === 'undefined' || !navigator.geolocation) return Promise.resolve(null)
  return new Promise((resolve) => {
    navigator.geolocation.getCurrentPosition(
      (position) => resolve({ latitude: position.coords.latitude, longitude: position.coords.longitude }),
      () => resolve(null),
      { enableHighAccuracy: true, timeout: timeoutMs, maximumAge: 60_000 },
    )
  })
}
