import { useEffect, useState } from 'react';
import { Bot, Send, ShieldCheck } from 'lucide-react';
import DashboardLayout from '../../components/dashboard/DashboardLayout';
import { getNavConfigForRoles } from '../../components/dashboard/dashboardNavConfig';
import Button from '../../components/common/Button';
import ErrorMessage from '../../components/common/ErrorMessage';
import { useAuth } from '../../hooks/useAuth';
import { assistantService } from '../../services/assistantService';

export default function BusinessAssistant() {
  const { roles, permissions } = useAuth();
  const { roleLabel, navItems } = getNavConfigForRoles(roles, permissions);

  const [question, setQuestion] = useState('');
  const [suggestions, setSuggestions] = useState([]);
  const [response, setResponse] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    assistantService.getSuggestions().then(setSuggestions).catch(() => {});
  }, []);

  const ask = async (qText = question) => {
    if (!qText.trim()) return;
    setLoading(true);
    setError('');
    try {
      const res = await assistantService.query({ question: qText });
      setResponse(res);
    } catch (err) {
      setError(err?.message || 'Unable to query Business Intelligence Assistant.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <DashboardLayout
      title="Read-Only Wholesale Business Assistant"
      roleLabel={roleLabel}
      breadcrumbs={[{ label: 'Intelligence' }, { label: 'Business Assistant' }]}
      navItems={navItems}
    >
      <div className="space-y-6">
        <div className="rounded-2xl border border-emerald-100 bg-white p-5 shadow-sm">
          <div className="mb-3 flex items-center gap-2 text-xs font-semibold text-emerald-800">
            <ShieldCheck className="h-4 w-4" />
            Allowlisted Read-Only BI Engine · Role & Permission Enforced · Zero SQL/Mutation Execution
          </div>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              ask();
            }}
            className="flex flex-col gap-3 sm:flex-row"
          >
            <input
              type="text"
              value={question}
              onChange={(e) => setQuestion(e.target.value)}
              placeholder="Ask about sales, P&L, wastage, expiry risks, supplier scores, credit aging, or forecasts..."
              className="flex-1 rounded-xl border border-gray-200 px-4 py-2.5 text-sm focus:border-emerald-700 focus:outline-none"
            />
            <Button type="submit" variant="primary" disabled={loading}>
              <Send className="h-4 w-4" />
              {loading ? 'Querying BI...' : 'Ask Assistant'}
            </Button>
          </form>

          {suggestions.length > 0 && (
            <div className="mt-4 flex flex-wrap gap-2">
              {suggestions.map((s) => (
                <button
                  key={s}
                  type="button"
                  onClick={() => {
                    setQuestion(s);
                    ask(s);
                  }}
                  className="rounded-full border border-emerald-200 bg-emerald-50/70 px-3 py-1 text-xs font-medium text-emerald-900 hover:bg-emerald-100"
                >
                  {s}
                </button>
              ))}
            </div>
          )}
        </div>

        {error && <ErrorMessage message={error} />}

        {response && (
          <div className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm space-y-4">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <Bot className="h-5 w-5 text-emerald-700" />
                <span className="font-mono text-xs font-bold text-emerald-800">{response.recognizedIntent}</span>
              </div>
              <span className="text-xs text-gray-500">
                Source: {response.dataSource} ({response.fromDate} to {response.toDate})
              </span>
            </div>
            <p className="text-base font-medium text-gray-900">{response.answerSummary}</p>

            {response.tableRows && response.tableRows.length > 0 && (
              <div className="overflow-x-auto rounded-xl border border-gray-100">
                <table className="min-w-full divide-y divide-gray-200 text-xs">
                  <thead className="bg-gray-50 text-left font-semibold uppercase text-gray-700">
                    <tr>
                      {Object.keys(response.tableRows[0]).map((col) => (
                        <th key={col} className="px-3 py-2">{col}</th>
                      ))}
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-100">
                    {response.tableRows.map((row, idx) => (
                      <tr key={idx}>
                        {Object.values(row).map((val, cIdx) => (
                          <td key={cIdx} className="px-3 py-2">{String(val)}</td>
                        ))}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            <p className="text-xs text-gray-500">{response.disclaimer}</p>
          </div>
        )}
      </div>
    </DashboardLayout>
  );
}
