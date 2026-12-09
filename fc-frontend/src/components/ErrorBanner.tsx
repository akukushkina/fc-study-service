export default function ErrorBanner({ error }: { error: unknown }) {
  if (!error) {
    return null;
  }
  const message = error instanceof Error ? error.message : 'Something went wrong.';
  return (
    <div className="error-banner" role="alert">
      {message}
    </div>
  );
}
