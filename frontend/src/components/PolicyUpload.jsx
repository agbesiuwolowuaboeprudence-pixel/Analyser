import { useState } from 'react';

const SAMPLE = {
  users: [
    { id: 'alice', name: 'Alice' },
    { id: 'bob', name: 'Bob' },
    { id: 'carol', name: 'Carol' },
  ],
  roles: [
    { id: 'viewer', name: 'Viewer' },
    { id: 'editor', name: 'Editor' },
    { id: 'payer', name: 'Payer' },
    { id: 'approver', name: 'Approver' },
    { id: 'ghost', name: 'Ghost' },
  ],
  permissions: [
    { id: 'invoice.read', resource: 'invoice', action: 'read' },
    { id: 'invoice.pay', resource: 'invoice', action: 'pay' },
    { id: 'invoice.approve', resource: 'invoice', action: 'approve' },
    { id: 'invoice.purge', resource: 'invoice', action: 'delete' },
  ],
  userRoleAssignments: [
    { userId: 'alice', roleId: 'viewer' },
    { userId: 'bob', roleId: 'payer' },
    { userId: 'bob', roleId: 'approver' },
  ],
  permissionRoleAssignments: [
    { roleId: 'viewer', permissionId: 'invoice.read' },
    { roleId: 'editor', permissionId: 'invoice.read' },
    { roleId: 'editor', permissionId: 'invoice.read', effect: 'DENY' },
    { roleId: 'payer', permissionId: 'invoice.pay' },
    { roleId: 'approver', permissionId: 'invoice.approve' },
    { roleId: 'approver', permissionId: 'invoice.read' },
  ],
  hierarchy: [{ senior: 'approver', junior: 'viewer' }],
  sodConstraints: [
    { id: 'sod-1', description: 'Pay vs approve', mutuallyExclusiveRoles: ['payer', 'approver'] },
  ],
};

export default function PolicyUpload({ onAnalyse, loading }) {
  const [format, setFormat] = useState('JSON');
  const [content, setContent] = useState(JSON.stringify(SAMPLE, null, 2));

  async function onFile(e) {
    const file = e.target.files?.[0];
    if (!file) return;
    setContent(await file.text());
    setFormat(/\.ya?ml$/i.test(file.name) ? 'YAML' : 'JSON');
    e.target.value = '';
  }

  return (
    <section>
      <label>
        Format{' '}
        <select value={format} onChange={(e) => setFormat(e.target.value)}>
          <option>JSON</option>
          <option>YAML</option>
        </select>
      </label>{' '}
      <label>
        or upload a file{' '}
        <input type="file" accept=".json,.yaml,.yml,application/json" onChange={onFile} />
      </label>
      <textarea
        value={content}
        onChange={(e) => setContent(e.target.value)}
        rows={18}
        spellCheck={false}
        style={{ display: 'block', width: '100%', margin: '0.75rem 0', fontFamily: 'monospace' }}
      />
      <button onClick={() => onAnalyse(format, content)} disabled={loading || !content.trim()}>
        {loading ? 'Analysing…' : 'Analyse'}
      </button>
    </section>
  );
}
