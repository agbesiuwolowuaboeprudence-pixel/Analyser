const COLORS = {
  CRITICAL: '#7f1d1d',
  HIGH: '#b91c1c',
  MEDIUM: '#b45309',
  LOW: '#1d4ed8',
  INFO: '#4b5563',
};

export default function AnalysisResults({ result }) {
  const { findings, summary } = result;

  return (
    <section style={{ marginTop: '2rem' }}>
      <h2>Results ({findings.length})</h2>
      <p>
        {Object.entries(summary).map(([sev, n]) => (
          <span key={sev} style={{ marginRight: '1rem' }}>
            {sev}: <strong>{n}</strong>
          </span>
        ))}
      </p>
      {findings.length === 0 && <p>No issues found.</p>}
      {findings.map((f, i) => (
        <article
          key={i}
          style={{ border: '1px solid #ddd', borderRadius: 6, padding: '0.75rem', marginBottom: '0.75rem' }}
        >
          <span
            style={{
              background: COLORS[f.severity],
              color: '#fff',
              borderRadius: 4,
              padding: '2px 8px',
              fontSize: 12,
              marginRight: 8,
            }}
          >
            {f.severity}
          </span>
          <strong>{f.type}</strong>
          <p style={{ margin: '0.5rem 0' }}>{f.message}</p>
          {f.subjects.length > 0 && (
            <p style={{ margin: '0.25rem 0', fontSize: 13, color: '#555' }}>
              Involves: {f.subjects.join(', ')}
            </p>
          )}
          <em>Fix: {f.remediation}</em>
        </article>
      ))}
    </section>
  );
}
