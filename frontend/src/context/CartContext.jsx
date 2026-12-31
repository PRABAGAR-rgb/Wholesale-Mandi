import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { CartContext } from './cartContextObject';
import { useAuth } from '../hooks/useAuth';
import { ROLES } from '../constants/roles';
import { getProductBySlug } from '../services/productService';
import { cartService } from '../services/cartService';
import { calculateWholesaleEstimate } from '../utils/priceCalculator';
import { validateWholesaleQuantity } from '../utils/quantityValidator';

function getGuestStorageKey(tabId) {
  return `freshbulk_cart_preview_guest_${tabId || 'default'}`;
}

function sanitizeGuestItem(item) {
  if (!item || !item.productId || !item.slug) return null;
  return {
    productId: Number(item.productId),
    slug: String(item.slug),
    name: String(item.name || ''),
    sku: String(item.sku || ''),
    categoryName: String(item.categoryName || ''),
    categorySlug: String(item.categorySlug || ''),
    supplierName: String(item.supplierName || ''),
    baseUnit: String(item.baseUnit || 'KG'),
    basePrice: Number(item.basePrice || 0),
    minimumOrderQuantity: Number(item.minimumOrderQuantity || 1),
    quantityIncrement: Number(item.quantityIncrement || 1),
    availableStock:
      item.availableStock === null || item.availableStock === undefined
        ? null
        : Number(item.availableStock),
    inStock: item.inStock !== false,
    primaryImageUrl: item.primaryImageUrl || null,
    bulkPricingTiers: Array.isArray(item.bulkPricingTiers) ? item.bulkPricingTiers : [],
    quantity: Number(item.quantity || item.minimumOrderQuantity || 1),
  };
}

function readGuestCart(storageKey) {
  try {
    const raw = localStorage.getItem(storageKey);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [];
    return parsed.map(sanitizeGuestItem).filter(Boolean);
  } catch {
    return [];
  }
}

function mapServerCartItem(dto) {
  return {
    id: dto.id,
    productId: dto.productId,
    slug: dto.slug,
    name: dto.productName,
    sku: dto.sku,
    categoryName: dto.categoryName,
    categorySlug: dto.categorySlug,
    supplierId: dto.supplierId,
    supplierName: dto.supplierName,
    baseUnit: dto.sellingUnit,
    qualityGrade: dto.qualityGrade,
    basePrice: Number(dto.baseUnitPrice || 0),
    minimumOrderQuantity: Number(dto.minimumOrderQuantity || 1),
    quantityIncrement: Number(dto.quantityIncrement || 1),
    availableStock: Number(dto.availableStock ?? 0),
    inStock: dto.available && Number(dto.availableStock ?? 0) > 0,
    available: Boolean(dto.available),
    availabilityStatus: dto.availabilityStatus,
    availabilityMessage: dto.availabilityMessage,
    primaryImageUrl: dto.primaryImageUrl || null,
    quantity: Number(dto.quantity || 0),
    applicableUnitPrice: Number(dto.applicableUnitPrice || 0),
    applicableTier: dto.appliedTierMinimumQuantity
      ? {
          minimumQuantity: dto.appliedTierMinimumQuantity,
          maximumQuantity: dto.appliedTierMaximumQuantity,
          pricePerUnit: dto.applicableUnitPrice,
        }
      : null,
    estimatedSubtotal: Number(dto.lineSubtotal || 0),
    estimatedSavings: Number(dto.lineDiscountAmount || 0),
    taxRate: Number(dto.taxRate || 0),
    lineTaxAmount: Number(dto.lineTaxAmount || 0),
    lineTotalWithTax: Number(dto.lineTotalWithTax || 0),
  };
}

export function CartProvider({ children }) {
  const { user, isAuthenticated, hasRole, tabId } = useAuth();
  const isPersistentCustomer = Boolean(isAuthenticated && user?.id && hasRole(ROLES.CUSTOMER));
  const guestKey = getGuestStorageKey(tabId);

  const sessionKeyRef = useRef('');
  const currentSessionKey = isPersistentCustomer ? `customer_${user.id}_${tabId}` : guestKey;
  sessionKeyRef.current = currentSessionKey;

  const [guestItems, setGuestItems] = useState(() => (isPersistentCustomer ? [] : readGuestCart(guestKey)));
  const [serverCart, setServerCart] = useState(null);
  const [cartLoading, setCartLoading] = useState(false);
  const [isRevalidating, setIsRevalidating] = useState(false);
  const [revalidationWarnings, setRevalidationWarnings] = useState([]);

  const applyServerCart = useCallback((cartDto) => {
    setServerCart(cartDto);
    setRevalidationWarnings(Array.isArray(cartDto?.blockingMessages) && cartDto?.items?.length > 0
      ? cartDto.blockingMessages
      : []);
  }, []);

  const loadPersistentCart = useCallback(async () => {
    if (!isPersistentCustomer) return null;
    setCartLoading(true);
    try {
      const pendingGuestItems = readGuestCart(guestKey);
      let dto;
      if (pendingGuestItems.length > 0) {
        dto = await cartService.syncPreview(
          pendingGuestItems.map((i) => ({
            productId: i.productId,
            quantity: i.quantity,
            sellingUnit: i.baseUnit,
          }))
        );
        try {
          localStorage.removeItem(guestKey);
        } catch {
          // Ignore storage cleanup error
        }
      } else {
        dto = await cartService.getCart();
      }
      if (sessionKeyRef.current === currentSessionKey) {
        applyServerCart(dto);
      }
      return dto;
    } catch {
      return null;
    } finally {
      if (sessionKeyRef.current === currentSessionKey) {
        setCartLoading(false);
      }
    }
  }, [isPersistentCustomer, guestKey, currentSessionKey, applyServerCart]);

  useEffect(() => {
    setRevalidationWarnings([]);
    if (isPersistentCustomer) {
      setGuestItems([]);
      loadPersistentCart();
    } else {
      setServerCart(null);
      setGuestItems(readGuestCart(guestKey));
    }
  }, [isPersistentCustomer, guestKey, loadPersistentCart]);

  // Persist guest cart preview only when unauthenticated (tab-scoped guest key)
  useEffect(() => {
    if (isPersistentCustomer) return;
    try {
      const sanitized = guestItems.map(sanitizeGuestItem).filter(Boolean);
      localStorage.setItem(guestKey, JSON.stringify(sanitized));
    } catch {
      // Ignore storage quota issues
    }
  }, [guestItems, guestKey, isPersistentCustomer]);

  const revalidateCart = useCallback(async () => {
    if (isPersistentCustomer) {
      setIsRevalidating(true);
      try {
        const dto = await cartService.getCart();
        if (sessionKeyRef.current === currentSessionKey) {
          applyServerCart(dto);
        }
      } catch (err) {
        setRevalidationWarnings([err?.message || 'Unable to refresh server cart.']);
      } finally {
        setIsRevalidating(false);
      }
      return;
    }

    const snapshot = readGuestCart(guestKey);
    if (snapshot.length === 0) {
      setRevalidationWarnings([]);
      return;
    }

    setIsRevalidating(true);
    const warnings = [];
    try {
      const updated = await Promise.all(
        snapshot.map(async (item) => {
          try {
            const latest = await getProductBySlug(item.slug);
            const validation = validateWholesaleQuantity({
              quantity: item.quantity,
              minimumOrderQuantity: latest.minimumOrderQuantity,
              quantityIncrement: latest.quantityIncrement,
              availableStock: latest.availableStock,
            });
            if (!latest.inStock) {
              warnings.push(`${latest.name} is currently out of stock.`);
            } else if (!validation.valid) {
              warnings.push(`${latest.name}: ${validation.message}`);
            }
            return sanitizeGuestItem({
              ...item,
              name: latest.name,
              sku: latest.sku,
              categoryName: latest.categoryName,
              categorySlug: latest.categorySlug,
              supplierName: latest.supplierName,
              baseUnit: latest.baseUnit,
              basePrice: latest.basePrice,
              minimumOrderQuantity: latest.minimumOrderQuantity,
              quantityIncrement: latest.quantityIncrement,
              availableStock: latest.availableStock,
              inStock: latest.inStock,
              primaryImageUrl: latest.images?.[0]?.imageUrl || item.primaryImageUrl,
              bulkPricingTiers: latest.bulkPricingTiers || [],
            });
          } catch (err) {
            if (err?.status === 404) {
              warnings.push(`${item.name} is no longer available in the active catalogue.`);
              return { ...item, inStock: false, availableStock: 0 };
            }
            return item;
          }
        })
      );
      if (sessionKeyRef.current === currentSessionKey) {
        setGuestItems(updated.filter(Boolean));
        setRevalidationWarnings(warnings);
      }
    } finally {
      setIsRevalidating(false);
    }
  }, [isPersistentCustomer, guestKey, currentSessionKey, applyServerCart]);

  const addItem = useCallback(
    async (product, requestedQuantity) => {
      const qty = Number(requestedQuantity || product.minimumOrderQuantity || 1);
      if (isPersistentCustomer) {
        try {
          const dto = await cartService.addItem({
            productId: product.id,
            quantity: qty,
            sellingUnit: product.baseUnit,
          });
          applyServerCart(dto);
          return { ok: true, message: `${product.name} added to your wholesale cart.` };
        } catch (err) {
          return { ok: false, message: err?.message || `Unable to add ${product.name} to cart.` };
        }
      }

      const check = validateWholesaleQuantity({
        quantity: qty,
        minimumOrderQuantity: product.minimumOrderQuantity,
        quantityIncrement: product.quantityIncrement,
        availableStock: product.availableStock,
      });
      if (!check.valid) {
        return { ok: false, message: check.message };
      }

      setGuestItems((prev) => {
        const existingIndex = prev.findIndex((i) => i.productId === product.id);
        const baseSnapshot = sanitizeGuestItem({
          productId: product.id,
          slug: product.slug,
          name: product.name,
          sku: product.sku,
          categoryName: product.categoryName,
          categorySlug: product.categorySlug,
          supplierName: product.supplierName,
          baseUnit: product.baseUnit,
          basePrice: product.basePrice,
          minimumOrderQuantity: product.minimumOrderQuantity,
          quantityIncrement: product.quantityIncrement,
          availableStock: product.availableStock,
          inStock: product.inStock,
          primaryImageUrl: product.primaryImageUrl || product.images?.[0]?.imageUrl || null,
          bulkPricingTiers: product.bulkPricingTiers || [],
          quantity: qty,
        });

        if (existingIndex === -1) {
          return [...prev, baseSnapshot];
        }
        const next = [...prev];
        next[existingIndex] = { ...baseSnapshot, quantity: qty };
        return next;
      });

      return { ok: true, message: `${product.name} updated in cart preview.` };
    },
    [isPersistentCustomer, applyServerCart]
  );

  const updateItemQuantity = useCallback(
    async (productId, nextQuantity) => {
      if (isPersistentCustomer) {
        try {
          const dto = await cartService.updateQuantity(productId, Number(nextQuantity));
          applyServerCart(dto);
          return { ok: true, message: '' };
        } catch (err) {
          return { ok: false, message: err?.message || 'Unable to update cart quantity.' };
        }
      }

      let outcome = { ok: true, message: '' };
      setGuestItems((prev) =>
        prev.map((item) => {
          if (item.productId !== productId) return item;
          const check = validateWholesaleQuantity({
            quantity: nextQuantity,
            minimumOrderQuantity: item.minimumOrderQuantity,
            quantityIncrement: item.quantityIncrement,
            availableStock: item.availableStock,
          });
          if (!check.valid) {
            outcome = { ok: false, message: check.message };
            return item;
          }
          return { ...item, quantity: Number(nextQuantity) };
        })
      );
      return outcome;
    },
    [isPersistentCustomer, applyServerCart]
  );

  const removeItem = useCallback(
    async (productId) => {
      if (isPersistentCustomer) {
        try {
          const dto = await cartService.removeItem(productId);
          applyServerCart(dto);
          return { ok: true };
        } catch (err) {
          return { ok: false, message: err?.message || 'Unable to remove item.' };
        }
      }
      setGuestItems((prev) => prev.filter((item) => item.productId !== productId));
      return { ok: true };
    },
    [isPersistentCustomer, applyServerCart]
  );

  const clearCart = useCallback(async () => {
    if (isPersistentCustomer) {
      try {
        const dto = await cartService.clearCart();
        applyServerCart(dto);
      } catch {
        // Ignore clear error gracefully
      }
      return;
    }
    setGuestItems([]);
    setRevalidationWarnings([]);
  }, [isPersistentCustomer, applyServerCart]);

  const moveToWishlist = useCallback(
    async (productId) => {
      if (!isPersistentCustomer) {
        return { ok: false, message: 'Sign in as a customer to save items to your wishlist.' };
      }
      try {
        const dto = await cartService.moveToWishlist(productId);
        applyServerCart(dto);
        return { ok: true, message: 'Item moved to wishlist.' };
      } catch (err) {
        return { ok: false, message: err?.message || 'Unable to move item to wishlist.' };
      }
    },
    [isPersistentCustomer, applyServerCart]
  );

  const moveWishlistToCart = useCallback(
    async (productId, quantity) => {
      if (!isPersistentCustomer) {
        return { ok: false, message: 'Sign in as a customer to move items to cart.' };
      }
      try {
        const dto = await cartService.moveWishlistToCart(productId, quantity);
        applyServerCart(dto);
        return { ok: true, message: 'Wishlist item moved to your wholesale cart.' };
      } catch (err) {
        return { ok: false, message: err?.message || 'Unable to move wishlist item to cart.' };
      }
    },
    [isPersistentCustomer, applyServerCart]
  );

  const guestEnrichedItems = useMemo(() => {
    return guestItems.map((item) => {
      const estimate = calculateWholesaleEstimate({
        quantity: item.quantity,
        basePrice: item.basePrice,
        bulkPricingTiers: item.bulkPricingTiers,
      });
      return {
        ...item,
        available: item.inStock,
        applicableUnitPrice: estimate.applicableUnitPrice,
        applicableTier: estimate.applicableTier,
        estimatedSubtotal: estimate.estimatedSubtotal,
        estimatedSavings: estimate.estimatedSavings,
        taxRate: 0,
        lineTaxAmount: 0,
        lineTotalWithTax: estimate.estimatedSubtotal,
      };
    });
  }, [guestItems]);

  const items = useMemo(() => {
    if (isPersistentCustomer) {
      return (serverCart?.items || []).map(mapServerCartItem);
    }
    return guestEnrichedItems;
  }, [isPersistentCustomer, serverCart, guestEnrichedItems]);

  const baseSubtotal = useMemo(() => {
    if (isPersistentCustomer) return Number(serverCart?.baseSubtotal || 0);
    return Math.round(
      (guestEnrichedItems.reduce((sum, i) => sum + i.basePrice * i.quantity, 0) + Number.EPSILON) * 100
    ) / 100;
  }, [isPersistentCustomer, serverCart, guestEnrichedItems]);

  const estimatedSubtotal = useMemo(() => {
    if (isPersistentCustomer) return Number(serverCart?.wholesaleSubtotal || 0);
    return Math.round(
      (guestEnrichedItems.reduce((sum, i) => sum + i.estimatedSubtotal, 0) + Number.EPSILON) * 100
    ) / 100;
  }, [isPersistentCustomer, serverCart, guestEnrichedItems]);

  const estimatedSavings = useMemo(() => {
    if (isPersistentCustomer) return Number(serverCart?.totalDiscount || 0);
    return Math.round(
      (guestEnrichedItems.reduce((sum, i) => sum + i.estimatedSavings, 0) + Number.EPSILON) * 100
    ) / 100;
  }, [isPersistentCustomer, serverCart, guestEnrichedItems]);

  const taxAmount = isPersistentCustomer ? Number(serverCart?.taxAmount || 0) : 0;
  const estimatedDeliveryCharge = isPersistentCustomer ? Number(serverCart?.estimatedDeliveryCharge || 0) : 0;
  const estimatedTotal = isPersistentCustomer
    ? Number(serverCart?.estimatedTotal || 0)
    : estimatedSubtotal;
  const checkoutEligible = isPersistentCustomer ? Boolean(serverCart?.checkoutEligible) : false;

  const value = useMemo(
    () => ({
      items,
      itemCount: items.length,
      baseSubtotal,
      estimatedSubtotal,
      estimatedSavings,
      taxAmount,
      estimatedDeliveryCharge,
      estimatedTotal,
      checkoutEligible,
      isPersistentDbCart: isPersistentCustomer,
      cartLoading,
      isRevalidating,
      revalidationWarnings,
      addItem,
      updateItemQuantity,
      removeItem,
      clearCart,
      moveToWishlist,
      moveWishlistToCart,
      revalidateCart,
      applyServerCart,
      refreshServerCart: loadPersistentCart,
    }),
    [
      items,
      baseSubtotal,
      estimatedSubtotal,
      estimatedSavings,
      taxAmount,
      estimatedDeliveryCharge,
      estimatedTotal,
      checkoutEligible,
      isPersistentCustomer,
      cartLoading,
      isRevalidating,
      revalidationWarnings,
      addItem,
      updateItemQuantity,
      removeItem,
      clearCart,
      moveToWishlist,
      moveWishlistToCart,
      revalidateCart,
      applyServerCart,
      loadPersistentCart,
    ]
  );

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}
