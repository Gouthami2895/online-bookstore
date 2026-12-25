export default function Pagination({ page, onPageChange, disabled = false, label }) {
  if (!page || page.totalPages <= 1) return null;

  return (
    <nav className="pagination" aria-label={label}>
      <button
        className="secondary"
        disabled={disabled || page.first}
        onClick={() => onPageChange(Math.max(0, page.number - 1))}
      >
        Previous
      </button>
      <span>
        Page {page.number + 1} of {page.totalPages}
      </span>
      <button
        className="secondary"
        disabled={disabled || page.last}
        onClick={() => onPageChange(page.number + 1)}
      >
        Next
      </button>
    </nav>
  );
}
