// Small pieces used by several pages.

export function formatDate(iso) {
  return iso ? new Date(iso).toLocaleString() : "";
}

/** Shows the message of an API error, and the message of each wrong field. */
export function ErrorBox({ error }) {
  if (!error) return null;
  const fields = error.fields ? Object.entries(error.fields) : [];
  return (
    <div className="error" role="alert">
      <strong>{error.message}</strong>
      {fields.length > 0 && (
        <ul>
          {fields.map(([name, text]) => (
            <li key={name}>
              {name}: {text}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

export function StatusBadge({ status }) {
  return <span className={"badge badge-" + String(status).toLowerCase()}>{status}</span>;
}
