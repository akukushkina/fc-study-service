// "2026-12-20" (LocalDate from the backend). Parsed as a local date so it does not shift by a day.
export function formatDate(isoDate: string): string {
  const [year, month, day] = isoDate.split('-').map(Number);
  return new Date(year, month - 1, day).toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' });
}

// "2026-12-01T10:00:00Z" (Instant from the backend).
export function formatDateTime(instant: string): string {
  return new Date(instant).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' });
}

export function formatDays(days: number): string {
  return days === 1 ? '1 day' : `${days} days`;
}
