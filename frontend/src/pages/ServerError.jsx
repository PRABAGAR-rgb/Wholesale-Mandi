import { AlertTriangle, Wrench } from 'lucide-react';
import { Link } from 'react-router-dom';
import SeoHead from '../components/common/SeoHead';
import { ROUTES } from '../constants/routes';

export default function ServerError({ code = '500', title = 'Temporary Service Issue', message }) {
  const isMaintenance = code === '503';
  return (
    <div className="flex min-h-[70vh] items-center justify-center px-4 py-16">
      <SeoHead title={`${code} – ${title} | FreshBulk`} noIndex />
      <div className="max-w-lg rounded-2xl border border-emerald-100 bg-white p-8 text-center shadow-sm">
        <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-full bg-amber-100 text-amber-700">
          {isMaintenance ? <Wrench className="h-6 w-6" /> : <AlertTriangle className="h-6 w-6" />}
        </div>
        <p className="mt-4 font-mono text-xs font-bold text-emerald-800">HTTP {code}</p>
        <h1 className="mt-1 font-display text-2xl font-bold text-dark">{title}</h1>
        <p className="mt-2 text-sm text-muted">
          {message || 'Unable to process your request cleanly at this moment. Existing order and financial records remain intact.'}
        </p>
        <Link
          to={ROUTES.HOME}
          className="mt-6 inline-block rounded-xl bg-emerald-800 px-5 py-2.5 text-sm font-semibold text-white hover:bg-emerald-900"
        >
          Back to Home
        </Link>
      </div>
    </div>
  );
}
