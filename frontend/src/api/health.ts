/** Mirrors HealthController.HealthResponse in the backend. */
export interface HealthResponse {
  status: 'UP' | 'DOWN'
  database: string | null
  time: string
}

export async function fetchHealth(signal?: AbortSignal): Promise<HealthResponse> {
  const response = await fetch('/api/health', { signal })
  if (!response.ok) {
    throw new Error(`Backend answered ${response.status}`)
  }
  return (await response.json()) as HealthResponse
}
