const LABELS: Record<string, string> = {
  UNDER_CONSIDERATION: 'Backlog',
  RESEARCH: 'Investigation Pending'
};

export function label(value: string | null | undefined): string {
  if (!value) return '—';
  return LABELS[value] ?? value.toLowerCase().split('_').map((part) => part.charAt(0).toUpperCase() + part.slice(1)).join(' ');
}

export function errorText(error: unknown): string {
  const http = error as { status?: number; error?: { message?: string } } | null;
  if (http?.error?.message) return http.error.message;
  if (http?.status === 0) return 'The network request did not complete. Check the connection and try again.';
  if (http?.status === 401) return 'Sign in again to continue.';
  if (http?.status === 403) return 'You do not have permission to do that.';
  if (http?.status === 404) return 'That record could not be found.';
  if (http?.status === 429) return 'Too many requests. Wait a moment and try again.';
  return 'The request failed. Try again.';
}

export function actionError(error: unknown, failure: string): string {
  const message = errorText(error);
  if (message !== 'The request failed. Try again.') return message;
  return failure;
}

export function when(value: string | null | undefined): string {
  if (!value) return '';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' });
}

export function lines(value: string): string[] {
  return value.split('\n').map((line) => line.trim()).filter((line) => line.length > 0);
}

export function joined(value: unknown): string {
  return Array.isArray(value) ? value.map((item) => String(item)).join('\n') : '';
}
