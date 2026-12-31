import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { WishlistContext } from './wishlistContextObject';
import { useAuth } from '../hooks/useAuth';
import {
  addWishlistItem,
  getWishlist,
  getWishlistCount,
  removeWishlistItem,
} from '../services/wishlistService';

export function WishlistProvider({ children }) {
  const { user, sessionId, isAuthenticated } = useAuth();
  const isCustomer = Boolean(isAuthenticated && user?.roles?.includes('CUSTOMER'));

  const [items, setItems] = useState([]);
  const [count, setCount] = useState(0);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const activeSessionRef = useRef({ userId: user?.id || null, sessionId: sessionId || null });
  activeSessionRef.current = { userId: user?.id || null, sessionId: sessionId || null };

  const refreshWishlist = useCallback(
    async (signal) => {
      if (!isCustomer) {
        setItems([]);
        setCount(0);
        setError('');
        setLoading(false);
        return;
      }

      const snapshot = { userId: user?.id || null, sessionId: sessionId || null };
      setLoading(true);
      setError('');
      try {
        const [pageData, countVal] = await Promise.all([
          getWishlist(0, 50, signal),
          getWishlistCount(signal),
        ]);
        if (
          signal?.aborted ||
          activeSessionRef.current.userId !== snapshot.userId ||
          activeSessionRef.current.sessionId !== snapshot.sessionId
        ) {
          return;
        }
        const loadedItems = pageData?.content || [];
        setItems(loadedItems);
        setCount(typeof countVal === 'number' ? countVal : loadedItems.length);
      } catch (err) {
        if (err?.isCanceled || signal?.aborted) return;
        setError(err?.message || 'Unable to load saved wishlist items.');
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [isCustomer, sessionId, user?.id]
  );

  // Clear previous account's private wishlist immediately and cancel stale in-flight requests
  useEffect(() => {
    setItems([]);
    setCount(0);
    setError('');
    const controller = new AbortController();
    refreshWishlist(controller.signal);
    return () => controller.abort();
  }, [refreshWishlist]);

  const productIds = useMemo(() => new Set(items.map((item) => item.productId)), [items]);

  const isWishlisted = useCallback((productId) => productIds.has(Number(productId)), [productIds]);

  const toggleWishlist = useCallback(
    async (product) => {
      if (!isAuthenticated) {
        return {
          ok: false,
          requiresLogin: true,
          message: 'Sign in as a customer to save vegetables to your wishlist.',
        };
      }
      if (!isCustomer) {
        return {
          ok: false,
          requiresCustomerRole: true,
          message: 'Wishlist saving is available for customer accounts.',
        };
      }

      const productId = Number(product.id || product.productId);
      const currentlySaved = productIds.has(productId);
      const previousItems = items;
      const previousCount = count;

      setError('');

      if (currentlySaved) {
        setItems((prev) => prev.filter((item) => item.productId !== productId));
        setCount((prev) => Math.max(0, prev - 1));
        try {
          await removeWishlistItem(productId);
          return { ok: true, saved: false, message: 'Removed from wishlist.' };
        } catch (err) {
          setItems(previousItems);
          setCount(previousCount);
          const msg = err?.message || 'Failed to remove item from wishlist.';
          setError(msg);
          return { ok: false, message: msg };
        }
      }

      const optimisticItem = {
        id: `temp-${productId}`,
        productId,
        productName: product.name || product.productName,
        slug: product.slug,
        sku: product.sku,
        categoryName: product.categoryName,
        categorySlug: product.categorySlug,
        supplierName: product.supplierName,
        baseUnit: product.baseUnit,
        basePrice: product.basePrice,
        minimumOrderQuantity: product.minimumOrderQuantity,
        qualityGrade: product.qualityGrade,
        organic: Boolean(product.organic),
        availableStock: product.availableStock ?? 0,
        inStock: Boolean(product.inStock),
        primaryImageUrl: product.primaryImageUrl || product.images?.[0]?.imageUrl || null,
        addedAt: new Date().toISOString(),
      };

      setItems((prev) => [optimisticItem, ...prev]);
      setCount((prev) => prev + 1);
      try {
        const created = await addWishlistItem(productId);
        if (created) {
          setItems((prev) => prev.map((item) => (item.productId === productId ? created : item)));
        }
        return { ok: true, saved: true, message: 'Saved to wishlist.' };
      } catch (err) {
        setItems(previousItems);
        setCount(previousCount);
        const msg = err?.message || 'Failed to save item to wishlist.';
        setError(msg);
        return { ok: false, message: msg };
      }
    },
    [count, isAuthenticated, isCustomer, items, productIds]
  );

  const removeItem = useCallback(
    async (productId) => {
      const previousItems = items;
      const previousCount = count;
      setItems((prev) => prev.filter((item) => item.productId !== productId));
      setCount((prev) => Math.max(0, prev - 1));
      try {
        await removeWishlistItem(productId);
        return { ok: true };
      } catch (err) {
        setItems(previousItems);
        setCount(previousCount);
        return { ok: false, message: err?.message || 'Failed to remove wishlist item.' };
      }
    },
    [count, items]
  );

  const value = useMemo(
    () => ({
      items,
      count,
      loading,
      error,
      isCustomer,
      isWishlisted,
      toggleWishlist,
      removeItem,
      refreshWishlist: () => refreshWishlist(),
    }),
    [items, count, loading, error, isCustomer, isWishlisted, toggleWishlist, removeItem, refreshWishlist]
  );

  return <WishlistContext.Provider value={value}>{children}</WishlistContext.Provider>;
}
