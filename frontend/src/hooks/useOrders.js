import { useEffect, useState } from 'react';
import { orderApi } from '../api/orderApi.js';
import { DEFAULT_PAGE_SIZE } from '../constants/pagination.js';

export default function useOrders() {
  const [page, setPage] = useState(0);
  const [result, setResult] = useState({ key: null, orders: [], pagination: null, error: null });

  useEffect(() => {
    const controller = new AbortController();

    orderApi
      .list(page, DEFAULT_PAGE_SIZE, controller.signal)
      .then((pagination) => {
        if (!controller.signal.aborted) {
          setResult({ key: page, orders: pagination.content || [], pagination, error: null });
        }
      })
      .catch((error) => {
        if (error.name !== 'AbortError' && !controller.signal.aborted) {
          setResult({ key: page, orders: [], pagination: null, error });
        }
      });

    return () => controller.abort();
  }, [page]);

  const currentResult = result.key === page ? result : null;

  return {
    orders: currentResult?.orders || [],
    setPage,
    pagination: currentResult?.pagination || null,
    loading: !currentResult,
    error: currentResult?.error || null,
  };
}
