export default function ErrorMessage({ error }) {
  if (!error) return null;

  return (
    <div className="notice error" role="alert">
      {error.message || error}
      {error.validationErrors && Object.keys(error.validationErrors).length > 0 && (
        <ul>
          {Object.entries(error.validationErrors).map(([field, message]) => (
            <li key={field}>
              {field}: {message}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
