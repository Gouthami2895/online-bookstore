import { Link } from 'react-router-dom';

export default function Empty({ title, children, to = '/', action = 'Browse books' }) {
  return (
    <div className="empty">
      <h2>{title}</h2>
      <p>{children}</p>
      <Link className="button" to={to}>
        {action}
      </Link>
    </div>
  );
}
