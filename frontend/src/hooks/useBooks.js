import { useEffect, useState } from 'react';
import { bookApi } from '../api/bookApi.js';
import { DEFAULT_PAGE_SIZE } from '../constants/pagination.js';

export default function useBooks() {
  const [query, setQuery] = useState({ page: 0, search: '' });
  const [result, setResult] = useState(null);

  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;

    async function load() {
      try {
        const pagination = await bookApi.list(query.page, DEFAULT_PAGE_SIZE, query.search, signal);
        if (!signal.aborted) setResult({ query, pagination });
      } catch (error) {
        if (!signal.aborted) setResult({ query, error });
      }
    }

    let timer;
    if (query.debounce) timer = setTimeout(load, 300);
    else load();

    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [query]);

  return {
    books: result?.pagination?.content || [],
    pagination: result?.pagination,
    search: query.search,
    displayedSearch: result?.query.search || '',
    updateSearch: (search) => setQuery({ page: 0, search, debounce: true }),
    setPage: (page) => setQuery({ page, search: query.search }),
    initialLoading: !result,
    loading: result?.query !== query,
    error: result?.error,
  };
}
