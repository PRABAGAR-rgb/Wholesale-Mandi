import { useCallback, useEffect, useMemo, useState } from 'react';
import { getProducts } from '../services/productService';

export function useProducts(params = {}) {
  const [data, setData] = useState({
    content: [],
    page: 0,
    size: 20,
    totalElements: 0,
    totalPages: 0,
    first: true,
    last: true,
    empty: true,
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const serializedParams = useMemo(() => JSON.stringify(params), [params]);

  const fetchProducts = useCallback(
    async (signal) => {
      setLoading(true);
      setError(null);
      try {
        const parsed = JSON.parse(serializedParams);
        const result = await getProducts(parsed, signal);
        if (result) {
          setData(result);
        }
      } catch (err) {
        if (!err?.isCanceled) {
          setError(err?.message || 'Unable to load wholesale vegetables.');
        }
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [serializedParams]
  );

  useEffect(() => {
    const controller = new AbortController();
    fetchProducts(controller.signal);
    return () => controller.abort();
  }, [fetchProducts]);

  const reload = useCallback(() => {
    const controller = new AbortController();
    fetchProducts(controller.signal);
  }, [fetchProducts]);

  return { ...data, loading, error, reload };
}
