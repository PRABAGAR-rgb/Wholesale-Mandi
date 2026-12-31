import { CheckCircle2, Tag } from 'lucide-react';
import { formatCurrency, formatUnitLabel } from '../../utils/currencyFormatter';
import { findApplicableBulkTier, isTierCurrentlyActive } from '../../utils/priceCalculator';

function formatRange(minQty, maxQty, unitLabel) {
  const minText = Number(minQty);
  if (maxQty === null || maxQty === undefined) {
    return `${minText} ${unitLabel} and above`;
  }
  return `${minText} – ${Number(maxQty)} ${unitLabel}`;
}

export default function BulkPricingTable({
  tiers = [],
  basePrice,
  selectedQuantity,
  unit = 'KG',
  priceSourceLabel = 'FreshBulk catalogue price',
}) {
  const unitLabel = formatUnitLabel(unit);
  const activeTiers = (tiers || [])
    .filter((tier) => isTierCurrentlyActive(tier))
    .sort((a, b) => Number(a.minimumQuantity) - Number(b.minimumQuantity));

  const matchedTier = findApplicableBulkTier(selectedQuantity, activeTiers);

  return (
    <div className="rounded-2xl border border-gray-200 bg-white p-5 shadow-xs">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="inline-flex items-center gap-2 font-display text-base font-bold text-dark">
          <Tag className="h-4 w-4 text-accent" aria-hidden="true" />
          Wholesale Bulk Pricing Tiers
        </h3>
        <span className="rounded-full bg-mint-bg px-2.5 py-0.5 text-xs font-semibold text-primary">
          {priceSourceLabel}
        </span>
      </div>

      {activeTiers.length === 0 ? (
        <p className="mt-3 text-sm text-muted">
          Standard wholesale rate applies across all orderable quantities:{' '}
          <span className="font-semibold text-dark">
            {formatCurrency(basePrice)}/{unitLabel}
          </span>
          .
        </p>
      ) : (
        <div className="mt-4 overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead>
              <tr className="border-b border-gray-200 text-xs uppercase tracking-wider text-muted">
                <th className="pb-2.5 pr-4 font-semibold">Quantity Range</th>
                <th className="pb-2.5 pr-4 font-semibold">Price per {unitLabel}</th>
                <th className="pb-2.5 font-semibold text-right">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {activeTiers.map((tier) => {
                const isSelected = matchedTier?.id === tier.id;
                return (
                  <tr
                    key={tier.id || `${tier.minimumQuantity}-${tier.pricePerUnit}`}
                    className={isSelected ? 'bg-mint-bg/80 font-semibold text-primary-dark' : 'text-dark'}
                  >
                    <td className="py-2.5 pr-4">
                      {formatRange(tier.minimumQuantity, tier.maximumQuantity, unitLabel)}
                    </td>
                    <td className="py-2.5 pr-4 font-bold text-primary">
                      {formatCurrency(tier.pricePerUnit)}/{unitLabel}
                    </td>
                    <td className="py-2.5 text-right">
                      {isSelected ? (
                        <span className="inline-flex items-center gap-1 rounded-full bg-primary px-2.5 py-0.5 text-xs font-semibold text-white">
                          <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
                          Applied
                        </span>
                      ) : (
                        <span className="text-xs text-muted">Tier available</span>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      <p className="mt-3 text-xs text-muted">
        Estimated wholesale tier pricing preview. Final order rates and applicable taxes are confirmed during checkout.
      </p>
    </div>
  );
}
