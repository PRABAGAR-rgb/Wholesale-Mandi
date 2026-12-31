import { History } from 'lucide-react';
import DocumentStatusBadge from './DocumentStatusBadge';

export default function VerificationHistory({ history = [] }) {
  return (
    <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm">
      <div className="flex items-center gap-2">
        <History className="h-5 w-5 text-primary" aria-hidden="true" />
        <h2 className="font-display text-lg font-bold text-dark">Verification History</h2>
      </div>
      <p className="mt-1 text-xs text-muted">
        Complete chronological audit trail of document uploads, submissions, approvals, rejections, replacements, and expiry alerts.
      </p>

      {history.length === 0 ? (
        <p className="mt-4 rounded-xl bg-surface p-4 text-xs text-muted">
          No verification history recorded yet.
        </p>
      ) : (
        <div className="mt-4 overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-xs">
            <thead className="bg-surface text-left font-semibold uppercase text-muted">
              <tr>
                <th className="px-3 py-2.5">Timestamp</th>
                <th className="px-3 py-2.5">Document</th>
                <th className="px-3 py-2.5">Action</th>
                <th className="px-3 py-2.5">Status Transition</th>
                <th className="px-3 py-2.5">Actor / Reviewer</th>
                <th className="px-3 py-2.5">Reason / Notes</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {history.map((item) => (
                <tr key={item.id} className="hover:bg-mint-bg/20">
                  <td className="whitespace-nowrap px-3 py-2.5 text-muted">
                    {item.createdAt ? new Date(item.createdAt).toLocaleString() : '—'}
                  </td>
                  <td className="px-3 py-2.5 font-semibold text-dark">
                    {item.documentType ? `${item.documentType.replaceAll('_', ' ')} (${item.documentSide})` : 'Overall KYC'}
                  </td>
                  <td className="px-3 py-2.5 font-medium text-dark">
                    {item.actionType?.replaceAll('_', ' ')}
                  </td>
                  <td className="px-3 py-2.5">
                    <div className="flex items-center gap-1.5">
                      {item.previousStatus && (
                        <>
                          <DocumentStatusBadge status={item.previousStatus} />
                          <span className="text-muted">&rarr;</span>
                        </>
                      )}
                      <DocumentStatusBadge status={item.newStatus} />
                    </div>
                  </td>
                  <td className="px-3 py-2.5 text-dark">{item.reviewerName || 'System'}</td>
                  <td className="px-3 py-2.5 text-muted">
                    {item.reviewReason || item.reviewNotes || '—'}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
