import { useState } from 'react';
import PolicyUpload from './components/PolicyUpload.jsx';
import AnalysisResults from './components/AnalysisResults.jsx';

export default function App() {
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);

  async function analyse(format, content) {
    setLoading(true);
    setError(null);
    try {
      const res = await fetch('/api/policies/analyse', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ format, content }),
      });
      const body = await res.json();
      if (!res.ok) throw new Error(body.error || `Request failed (${res.status})`);
      setResult(body);
    } catch (e) {
      setResult(null);
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  return (
    <main style={{ maxWidth: 900, margin: '2rem auto', padding: '0 1rem', fontFamily: 'system-ui, sans-serif' }}>
      <h1>RBAC Policy Analyser</h1>
      <PolicyUpload onAnalyse={analyse} loading={loading} />
      {error && <p style={{ color: '#b91c1c' }}>{error}</p>}
      {result && <AnalysisResults result={result} />}
    </main>
  );
}
