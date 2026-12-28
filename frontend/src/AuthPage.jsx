import { useState } from "react";
import { api } from "./api.js";
import { ErrorBox } from "./ui.jsx";

const emptyRegister = {
  fullName: "",
  email: "",
  password: "",
  role: "RECEIVER",
  organizationName: "",
  phone: "",
  address: "",
};

export default function AuthPage({ onLoggedIn }) {
  const [mode, setMode] = useState("login");
  const [login, setLogin] = useState({ email: "", password: "" });
  const [reg, setReg] = useState(emptyRegister);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  async function submitLogin(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      onLoggedIn(await api.login(login.email, login.password));
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  async function submitRegister(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    const body = { ...reg };
    ["organizationName", "phone", "address"].forEach((key) => {
      if (!body[key].trim()) delete body[key];
    });
    try {
      await api.register(body);
      onLoggedIn(await api.login(reg.email, reg.password));
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  const setR = (key) => (e) => setReg({ ...reg, [key]: e.target.value });

  return (
    <div className="auth">
      <h1>FoodBridge</h1>
      <p>Surplus food from donors, to the people who can use it.</p>
      <div className="tabs">
        <button className={mode === "login" ? "active" : ""} onClick={() => { setMode("login"); setError(null); }}>
          Log in
        </button>
        <button className={mode === "register" ? "active" : ""} onClick={() => { setMode("register"); setError(null); }}>
          Register
        </button>
      </div>

      {mode === "login" ? (
        <form onSubmit={submitLogin}>
          <label>
            Email
            <input type="email" required value={login.email} onChange={(e) => setLogin({ ...login, email: e.target.value })} />
          </label>
          <label>
            Password
            <input type="password" required value={login.password} onChange={(e) => setLogin({ ...login, password: e.target.value })} />
          </label>
          <button type="submit" disabled={busy}>Log in</button>
        </form>
      ) : (
        <form onSubmit={submitRegister}>
          <label>
            I am a
            <select value={reg.role} onChange={setR("role")}>
              <option value="RECEIVER">receiver (charity, group or person)</option>
              <option value="DONOR">donor (shop, bakery, restaurant, ...)</option>
            </select>
          </label>
          <label>
            Full name
            <input required value={reg.fullName} onChange={setR("fullName")} />
          </label>
          <label>
            Organisation (optional)
            <input value={reg.organizationName} onChange={setR("organizationName")} />
          </label>
          <label>
            Email
            <input type="email" required value={reg.email} onChange={setR("email")} />
          </label>
          <label>
            Password (8 to 72 characters)
            <input type="password" required minLength={8} maxLength={72} value={reg.password} onChange={setR("password")} />
          </label>
          <label>
            Phone (optional)
            <input value={reg.phone} onChange={setR("phone")} />
          </label>
          <label>
            Address (optional)
            <input value={reg.address} onChange={setR("address")} />
          </label>
          <button type="submit" disabled={busy}>Create account</button>
        </form>
      )}
      <ErrorBox error={error} />
    </div>
  );
}
