import { useEffect, useState } from "react";
import { api, setUnauthorizedHandler } from "./api.js";
import AuthPage from "./AuthPage.jsx";
import DonorPage from "./DonorPage.jsx";
import ReceiverPage from "./ReceiverPage.jsx";
import { ErrorBox } from "./ui.jsx";

export default function App() {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    setUnauthorizedHandler(() => setUser(null));
    api
      .me()
      .then(setUser)
      .catch((e) => {
        if (e.status !== 401) setError(e);
      })
      .finally(() => setLoading(false));
  }, []);

  async function logout() {
    try {
      await api.logout();
    } finally {
      setUser(null);
    }
  }

  if (loading) return <p className="center">Loading...</p>;
  if (error) return <ErrorBox error={error} />;
  if (!user) return <AuthPage onLoggedIn={setUser} />;

  return (
    <div className="app">
      <header className="topbar">
        <h1>FoodBridge</h1>
        <div>
          {user.organizationName || user.fullName} ({user.role.toLowerCase()}){" "}
          <button onClick={logout}>Log out</button>
        </div>
      </header>
      <main>{user.role === "DONOR" ? <DonorPage /> : <ReceiverPage />}</main>
    </div>
  );
}
