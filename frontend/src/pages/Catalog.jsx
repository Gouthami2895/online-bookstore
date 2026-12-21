import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api/bookstore.js';
import { ErrorMessage, Loading, money } from '../components/common.jsx';

export default function Catalog({ user, onProtectedError }) {
  const [books, setBooks] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [search, setSearch] = useState('');
  const [pending, setPending] = useState(null);
  const [message, setMessage] = useState('');
  const navigate = useNavigate();

  useEffect(() => {
    const controller = new AbortController();
    api.books(controller.signal).then(setBooks).catch(error => {
      if (error.name !== 'AbortError') setError(error);
    }).finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, []);

  async function add(book) {
    if (!user) {
      navigate('/login', { state: { from: '/', message: 'Sign in to add books to your cart.' } });
      return;
    }
    setPending(book.id); setError(null); setMessage('');
    try {
      await api.addItem(book.id);
      setMessage(`Added one copy of "${book.title}" to your cart.`);
    } catch (error) {
      if (!onProtectedError(error)) setError(error);
    } finally { setPending(null); }
  }

  const query = search.trim().toLowerCase();
  const filtered = books.filter(book => (book.title + ' ' + book.author).toLowerCase().includes(query));

  return <>
    <section className="intro">
      <div><h1>Explore the bookstore</h1><p>Find your next programming read.</p></div>
      <label className="search">Search books<input type="search" placeholder="Title or author" value={search} onChange={e => setSearch(e.target.value)} /></label>
    </section>
    <ErrorMessage error={error} />
    {message && <div className="notice success" role="status">{message} <Link to="/cart">View cart</Link></div>}
    {loading ? <Loading /> : <>
      <p className="muted result-count">{filtered.length} {filtered.length === 1 ? 'book' : 'books'}</p>
      {!filtered.length && !error && <p>No books match your search.</p>}
      <div className="book-grid">
        {filtered.map(book => <article className="book-card" key={book.id}>
          <div className="book-heading">
            <span className="stock">{book.stockQuantity > 0 ? `${book.stockQuantity} in stock` : 'Out of stock'}</span>
            <h2>{book.title}</h2><p className="muted">{book.author}</p>
          </div>
          <div className="card-bottom"><strong className="price">{money(book.price)}</strong>
            <button disabled={pending !== null || book.stockQuantity <= 0} onClick={() => add(book)}>
              {pending === book.id ? 'Adding…' : 'Add to cart'}
            </button>
          </div>
        </article>)}
      </div>
    </>}
  </>;
}
