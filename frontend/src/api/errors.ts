export class ApiError extends Error {
  error: string

  constructor(error: string, message: string) {
    super(message)
    this.error = error
  }
}

export function errorMessage(error: unknown, fallback: string): string {
  return error instanceof ApiError ? error.message : fallback
}
