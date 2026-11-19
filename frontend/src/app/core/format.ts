const LABELS: Record<string, string> = {
  UNDER_CONSIDERATION: 'Backlog',
  RESEARCH: 'Investigation Pending'
};

export function label(value: string | null | undefined): string {
  if (!value) return '—';
  return LABELS[value] ?? value.toLowerCase().split('_').map((part) => part.charAt(0).toUpperCase() + part.slice(1)).join(' ');
}

export function errorText(error: unknown): string {
  const body = (error as { error?: { message?: string } } | null)?.error;
  if (body?.message) return body.message;
  return 'The request failed. Try again.';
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
