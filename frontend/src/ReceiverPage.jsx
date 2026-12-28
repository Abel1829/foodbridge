import { useCallback, useEffect, useState } from "react";
import { api } from "./api.js";
import { ErrorBox, StatusBadge, formatDate } from "./ui.jsx";

const PAGE_SIZE = 10;

export default function ReceiverPage() {
  const [categories, setCategories] = useState([]);
  const [categoryId, setCategoryId] = useState("");
  const [text, setText] = useState("");
  const [appliedText, setAppliedText] = useState("");
  const [page, setPage] = useState(0);
  const [result, setResult] = useState({ items: [], page: 0, totalPages: 0, totalItems: 0 });
  const [mine, setMine] = useState([]);
  const [requestingId, setRequestingId] = useState(null);
  const [message, setMessage] = useState("");
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState("");

  const loadBrowse = useCallback(async () => {
    try {
      setResult(await api.browse({ categoryId, q: appliedText, page, size: PAGE_SIZE }));
    } catch (e) {
      setError(e);
    }
  }, [categoryId, appliedText, page]);

  const loadMine = useCallback(async () => {
    try {
      setMine(await api.myRequests());
    } catch (e) {
      setError(e);
    }
  }, []);

  useEffect(() => {
    api.categories().then(setCategories).catch(setError);
  }, []);
  useEffect(() => {
    loadBrowse();
  }, [loadBrowse]);
  useEffect(() => {
    loadMine();
  }, [loadMine]);

  function search(e) {
    e.preventDefault();
    setPage(0);
    setAppliedText(text.trim());
  }

  async function sendRequest(listingId) {
    setError(null);
    setNotice("");
    try {
      await api.createRequest(listingId, message);
      setNotice("Request sent. The donor will decide.");
      setRequestingId(null);
      setMessage("");
    } catch (e) {
      setError(e);
    }
    await loadBrowse();
    await loadMine();
  }

  return (
    <div className="columns">
      <section>
        <h2>Available food</h2>
        <form className="filters" onSubmit={search}>
          <select value={categoryId} onChange={(e) => { setCategoryId(e.target.value); setPage(0); }}>
            <option value="">All categories</option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>{c.name}</option>
            ))}
          </select>
          <input placeholder="Search title or description" value={text} onChange={(e) => setText(e.target.value)} />
          <button type="submit">Search</button>
        </form>
        {notice && <p className="notice">{notice}</p>}
        <ErrorBox error={error} />
        {result.items.length === 0 && <p>Nothing available right now.</p>}
        <ul className="cards">
          {result.items.map((d) => (
            <li key={d.id} className="card">
              <div className="card-head"><strong>{d.title}</strong></div>
              <div>{d.quantity} {d.unit} · {d.categoryName} · from {d.donorName}</div>
              {d.description && <div>{d.description}</div>}
              <div>Allergens: {d.allergenInfo}</div>
              <div>Available until {formatDate(d.availableUntil)}</div>
              {requestingId === d.id ? (
                <div className="request-form">
                  <textarea rows={2} maxLength={1000} placeholder="Message for the donor (optional)" value={message} onChange={(e) => setMessage(e.target.value)} />
                  <div className="actions">
                    <button onClick={() => sendRequest(d.id)}>Send request</button>
                    <button onClick={() => { setRequestingId(null); setMessage(""); }}>Cancel</button>
                  </div>
                </div>
              ) : (
                <div className="actions">
                  <button onClick={() => { setRequestingId(d.id); setMessage(""); }}>Request this</button>
                </div>
              )}
            </li>
          ))}
        </ul>
        {result.totalPages > 1 && (
          <div className="pager">
            <button disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
            <span> Page {result.page + 1} of {result.totalPages} </span>
            <button disabled={page + 1 >= result.totalPages} onClick={() => setPage(page + 1)}>Next</button>
          </div>
        )}
      </section>

      <section>
        <h2>My requests</h2>
        {mine.length === 0 && <p>You have not requested anything yet.</p>}
        <ul className="cards">
          {mine.map((r) => (
            <li key={r.id} className="card">
              <div className="card-head">
                <strong>{r.donationTitle}</strong> <StatusBadge status={r.status} />
              </div>
              {r.message && <div className="message">"{r.message}"</div>}
              <div className="small">Sent {formatDate(r.requestedAt)}</div>
              {r.status === "APPROVED" && (
                <div className="pickup">Pickup address: <strong>{r.pickupAddress}</strong></div>
              )}
              {r.status === "REJECTED" && <div className="small">The donor chose another request, or cancelled the listing.</div>}
            </li>
          ))}
        </ul>
      </section>
    </div>
  );
}
