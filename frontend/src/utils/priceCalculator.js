/**
 * Pure frontend wholesale estimate calculator.
 * Never treated as authoritative billing/checkout pricing (server recalculates in Phase 6).
 */
export function isTierCurrentlyActive(tier, nowMs = Date.now()) {
  if (!tier || tier.active === false) {
    return false;
  }
  if (tier.effectiveFrom) {
    const fromMs = Date.parse(tier.effectiveFrom);
    if (!Number.isNaN(fromMs) && nowMs < fromMs) {
      return false;
    }
  }
  if (tier.effectiveUntil) {
    const untilMs = Date.parse(tier.effectiveUntil);
    if (!Number.isNaN(untilMs) && nowMs > untilMs) {
      return false;
    }
  }
  return true;
}

export function findApplicableBulkTier(quantity, bulkPricingTiers = [], nowMs = Date.now()) {
  const qty = Number(quantity);
  if (!Number.isFinite(qty) || qty <= 0 || !Array.isArray(bulkPricingTiers)) {
    return null;
  }

  const activeTiers = bulkPricingTiers
    .filter((tier) => isTierCurrentlyActive(tier, nowMs))
    .sort((a, b) => Number(a.minimumQuantity) - Number(b.minimumQuantity));

  for (const tier of activeTiers) {
    const min = Number(tier.minimumQuantity);
    const max = tier.maximumQuantity === null || tier.maximumQuantity === undefined
      ? Number.POSITIVE_INFINITY
      : Number(tier.maximumQuantity);
    if (qty >= min && qty <= max) {
      return tier;
    }
  }
  return null;
}

function roundPaise(value) {
  return Math.round((Number(value) + Number.EPSILON) * 100) / 100;
}

export function calculateWholesaleEstimate({
  quantity,
  basePrice,
  bulkPricingTiers = [],
}) {
  const qty = Number(quantity);
  const safeBasePrice = Number(basePrice);

  if (!Number.isFinite(qty) || qty <= 0 || !Number.isFinite(safeBasePrice) || safeBasePrice < 0) {
    return {
      quantity: 0,
      baseUnitPrice: Number.isFinite(safeBasePrice) ? safeBasePrice : 0,
      applicableUnitPrice: Number.isFinite(safeBasePrice) ? safeBasePrice : 0,
      applicableTier: null,
      estimatedSubtotal: 0,
      estimatedSavings: 0,
    };
  }

  const tier = findApplicableBulkTier(qty, bulkPricingTiers);
  const applicableUnitPrice = tier ? Number(tier.pricePerUnit) : safeBasePrice;
  const estimatedSubtotal = roundPaise(qty * applicableUnitPrice);
  const baseTotal = roundPaise(qty * safeBasePrice);
  const estimatedSavings = roundPaise(Math.max(0, baseTotal - estimatedSubtotal));

  return {
    quantity: qty,
    baseUnitPrice: safeBasePrice,
    applicableUnitPrice,
    applicableTier: tier,
    estimatedSubtotal,
    estimatedSavings,
  };
}
