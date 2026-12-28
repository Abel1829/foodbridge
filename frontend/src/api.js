// All calls to the backend. The browser sends the session cookie by itself (same address, see vite.config.js).

export class ApiError extends Error {
  constructor(status, code, message, fields) {
    super(message);
    this.status = status;
    this.code = code;
    this.fields = fields || null;
  }
}

let onUnauthorized = null;
/** Called when a protected call answers 401 (for example after the session timed out). */
export function setUnauthorizedHandler(fn) {
  onUnauthorized = fn;
}

async function call(method, path, body) {
  const options = { method, headers: {} };
  if (body !== undefined) {
    options.headers["Content-Type"] = "application/json";
    options.body = JSON.stringify(body);
  }
  const response = await fetch(path, options);
  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = null;
    }
  }
  if (!response.ok) {
    if (response.status === 401 && !path.startsWith("/api/auth/") && onUnauthorized) {
      onUnauthorized();
    }
    throw new ApiError(
      response.status,
      data && data.code,
      (data && data.message) || response.statusText || "Request failed",
      data && data.fields
    );
  }
  return data;
}

function query(params) {
  const clean = {};
  Object.entries(params).forEach(([key, value]) => {
    if (value !== "" && value !== null && value !== undefined) clean[key] = value;
  });
  return new URLSearchParams(clean).toString();
}

export const api = {
  me: () => call("GET", "/api/auth/me"),
  login: (email, password) => call("POST", "/api/auth/login", { email, password }),
  register: (data) => call("POST", "/api/auth/register", data),
  logout: () => call("POST", "/api/auth/logout"),
  categories: () => call("GET", "/api/categories"),
  browse: (params) => call("GET", "/api/donations?" + query(params)),
  createDonation: (body) => call("POST", "/api/donations", body),
  myDonations: () => call("GET", "/api/donations/mine"),
  cancelDonation: (id) => call("PATCH", `/api/donations/${id}/cancel`),
  donationRequests: (id) => call("GET", `/api/donations/${id}/requests`),
  approve: (requestId) => call("PATCH", `/api/requests/${requestId}/approve`),
  createRequest: (donationId, message) =>
    call("POST", `/api/donations/${donationId}/requests`, { message }),
  myRequests: () => call("GET", "/api/requests/mine"),
};
