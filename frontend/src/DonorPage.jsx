import { useCallback, useEffect, useState } from "react";
import { api } from "./api.js";
import { ErrorBox, StatusBadge, formatDate } from "./ui.jsx";

const emptyForm = {
  categoryId: "",
  title: "",
  description: "",
  quantity: "",
  unit: "",
  pickupAddress: "",
  availableUntil: "",
  allergenInfo: "",
};

export default function DonorPage() {
  const [categories, setCategories] = useState([]);
  const [listings, setListings] = useState([]);
  const [form, setForm] = useState(emptyForm);
  const [openId, setOpenId] = useState(null);
  const [requests, setRequests] = useState({});
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState("");
  const [busy, setBusy] = useState(false);

  const loadListings = useCallback(async () => {
    try {
      setListings(await api.myDonations());
    } catch (e) {
      setError(e);
    }
  }, []);

  useEffect(() => {
    api
      .categories()
      .then((list) => {
        setCategories(list);
        setForm((f) => (f.categoryId || list.length === 0 ? f : { ...f, categoryId: String(list[0].id) }));
      })
      .catch(setError);
    loadListings();
  }, [loadListings]);

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  async function createListing(e) {
    e.preventDefault();
    setError(null);
    setNotice("");
    setBusy(true);
    const body = {
      categoryId: Number(form.categoryId),
      title: form.title,
      description: form.description.trim() ? form.description : undefined,
      quantity: Number(form.quantity),
      unit: form.unit,
      pickupAddress: form.pickupAddress,
      availableUntil: form.availableUntil ? new Date(form.availableUntil).toISOString() : null,
      allergenInfo: form.allergenInfo,
    };
    try {
      await api.createDonation(body);
      setForm({ ...emptyForm, categoryId: form.categoryId });
      setNotice("Listing published.");
      await loadListings();
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  async function refreshRequests(listingId) {
    const data = await api.donationRequests(listingId);
    setRequests((r) => ({ ...r, [listingId]: data }));
  }

  async function toggleRequests(listingId) {
    if (openId === listingId) {
      setOpenId(null);
      return;
    }
    setError(null);
    setOpenId(listingId);
    try {
      await refreshRequests(listingId);
    } catch (e) {
      setError(e);
    }
  }

  async function cancel(listingId) {
    if (!window.confirm("Cancel this listing? Requests that are still waiting will be rejected.")) return;
    setError(null);
    setNotice("");
    try {
      await api.cancelDonation(listingId);
      setNotice("Listing cancelled.");
    } catch (e) {
      setError(e);
    }
    await loadListings();
    if (openId === listingId) await refreshRequests(listingId).catch(() => {});
  }

  async function approve(listingId, requestId) {
    setError(null);
    setNotice("");
    try {
      await api.approve(requestId);
      setNotice("Request approved. The listing is now reserved and the other requests were rejected.");
    } catch (e) {
      setError(e);
    }
    await loadListings();
    await refreshRequests(listingId).catch(() => {});
  }

  return (
    <div className="columns">
      <section>
        <h2>New listing</h2>
        <form onSubmit={createListing}>
          <label>
            Category
            <select required value={form.categoryId} onChange={set("categoryId")}>
              {categories.map((c) => (
                <option key={c.id} value={c.id}>{c.name}</option>
              ))}
            </select>
          </label>
          <label>
            Title
            <input required maxLength={150} value={form.title} onChange={set("title")} />
          </label>
          <label>
            Description (optional)
            <textarea rows={2} value={form.description} onChange={set("description")} />
          </label>
          <div className="row">
            <label>
              Quantity
              <input type="number" step="0.01" min="0.01" required value={form.quantity} onChange={set("quantity")} />
            </label>
            <label>
              Unit (kg, loaves, ...)
              <input required maxLength={30} value={form.unit} onChange={set("unit")} />
            </label>
          </div>
          <label>
            Pickup address
            <input required maxLength={255} value={form.pickupAddress} onChange={set("pickupAddress")} />
          </label>
          <label>
            Available until
            <input type="datetime-local" required value={form.availableUntil} onChange={set("availableUntil")} />
          </label>
          <label>
            Allergens (write "unknown" if you do not know)
            <input required maxLength={2000} value={form.allergenInfo} onChange={set("allergenInfo")} />
          </label>
          <button type="submit" disabled={busy}>Publish</button>
        </form>
      </section>

      <section>
        <h2>My listings</h2>
        {notice && <p className="notice">{notice}</p>}
        <ErrorBox error={error} />
        {listings.length === 0 && <p>No listings yet.</p>}
        <ul className="cards">
          {listings.map((l) => (
            <li key={l.id} className="card">
              <div className="card-head">
                <strong>{l.title}</strong> <StatusBadge status={l.status} />
              </div>
              <div>{l.quantity} {l.unit} · {l.categoryName}</div>
              <div>Until {formatDate(l.availableUntil)}{l.expired ? " (expired)" : ""}</div>
              <div className="actions">
                <button onClick={() => toggleRequests(l.id)}>
                  {openId === l.id ? "Hide requests" : "Requests"}
                </button>
                {l.status === "AVAILABLE" && <button onClick={() => cancel(l.id)}>Cancel listing</button>}
              </div>
              {openId === l.id && (
                <div className="requests">
                  {(requests[l.id] || []).length === 0 && <p>No requests yet.</p>}
                  <ul>
                    {(requests[l.id] || []).map((r) => (
                      <li key={r.id}>
                        <strong>{r.receiverName}</strong> <StatusBadge status={r.status} />
                        {r.message && <div className="message">"{r.message}"</div>}
                        <div className="small">Sent {formatDate(r.requestedAt)}</div>
                        {r.status === "PENDING" && l.status === "AVAILABLE" && (
                          <button onClick={() => approve(l.id, r.id)}>Approve</button>
                        )}
                      </li>
                    ))}
                  </ul>
                </div>
              )}
            </li>
          ))}
        </ul>
      </section>
    </div>
  );
}
