import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { ChevronDown, Download, ExternalLink, FileSpreadsheet, FileText, Loader2 } from 'lucide-react';
import { deliveryOpsService } from '../../services/deliveryOpsService';
import { ROUTES } from '../../constants/routes';
import { triggerBlobDownload } from '../../utils/downloadBlob';

export default function ExportDeliveryReportButton({
  defaultFilters = {},
  reportLinkState = {},
  onError,
  label = 'Export Report',
}) {
  const [open, setOpen] = useState(false);
  const [exportingFormat, setExportingFormat] = useState('');
  const menuRef = useRef(null);

  useEffect(() => {
    const handleOutside = (e) => {
      if (menuRef.current && !menuRef.current.contains(e.target)) {
        setOpen(false);
      }
    };
    const handleKey = (e) => {
      if (e.key === 'Escape') {
        setOpen(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    document.addEventListener('touchstart', handleOutside, { passive: true });
    document.addEventListener('keydown', handleKey);
    return () => {
      document.removeEventListener('mousedown', handleOutside);
      document.removeEventListener('touchstart', handleOutside);
      document.removeEventListener('keydown', handleKey);
    };
  }, []);

  const handleExport = async (format, ext) => {
    setExportingFormat(format);
    setOpen(false);
    try {
      const response = await deliveryOpsService.exportMyDeliveryReport({
        datePreset: 'ALL_TIME',
        ...defaultFilters,
        format,
      });
      triggerBlobDownload(response, `delivery-report.${ext}`);
    } catch (err) {
      if (onError) {
        onError(err?.message || `Unable to export ${format} delivery report.`);
      }
    } finally {
      setExportingFormat('');
    }
  };

  return (
    <div ref={menuRef} className="relative inline-block text-left print:hidden">
      <button
        type="button"
        onClick={() => setOpen((prev) => !prev)}
        disabled={Boolean(exportingFormat)}
        aria-haspopup="menu"
        aria-expanded={open}
        className="inline-flex min-h-[40px] items-center gap-2 rounded-xl border border-primary bg-primary px-4 py-2 text-xs font-semibold text-white shadow-xs transition hover:bg-primary-dark focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary disabled:opacity-60 cursor-pointer"
      >
        {exportingFormat ? (
          <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
        ) : (
          <Download className="h-4 w-4" aria-hidden="true" />
        )}
        <span>{exportingFormat ? `Exporting ${exportingFormat}...` : label}</span>
        <ChevronDown className={`h-3.5 w-3.5 transition-transform ${open ? 'rotate-180' : ''}`} aria-hidden="true" />
      </button>

      {open && (
        <div
          role="menu"
          aria-label="Export delivery report options"
          className="absolute right-0 z-40 mt-2 w-60 origin-top-right rounded-2xl border border-emerald-100 bg-white p-1.5 shadow-xl"
        >
          <button
            type="button"
            role="menuitem"
            onClick={() => handleExport('PDF', 'pdf')}
            className="flex min-h-[40px] w-full items-center gap-2.5 rounded-xl px-3 py-2 text-left text-xs font-semibold text-dark transition hover:bg-mint-bg hover:text-primary cursor-pointer"
          >
            <FileText className="h-4 w-4 text-red-600" aria-hidden="true" />
            <span>Download PDF (.pdf)</span>
          </button>
          <button
            type="button"
            role="menuitem"
            onClick={() => handleExport('EXCEL', 'xlsx')}
            className="flex min-h-[40px] w-full items-center gap-2.5 rounded-xl px-3 py-2 text-left text-xs font-semibold text-dark transition hover:bg-mint-bg hover:text-primary cursor-pointer"
          >
            <FileSpreadsheet className="h-4 w-4 text-emerald-700" aria-hidden="true" />
            <span>Download Excel (.xlsx)</span>
          </button>
          <button
            type="button"
            role="menuitem"
            onClick={() => handleExport('CSV', 'csv')}
            className="flex min-h-[40px] w-full items-center gap-2.5 rounded-xl px-3 py-2 text-left text-xs font-semibold text-dark transition hover:bg-mint-bg hover:text-primary cursor-pointer"
          >
            <FileText className="h-4 w-4 text-primary" aria-hidden="true" />
            <span>Download CSV (.csv)</span>
          </button>
          <div className="my-1 border-t border-gray-100" />
          <Link
            role="menuitem"
            to={ROUTES.DELIVERY_REPORTS}
            state={reportLinkState}
            onClick={() => setOpen(false)}
            className="flex min-h-[40px] w-full items-center justify-between gap-2 rounded-xl px-3 py-2 text-xs font-semibold text-primary transition hover:bg-mint-bg"
          >
            <span>Open Delivery Reports</span>
            <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
          </Link>
        </div>
      )}
    </div>
  );
}
