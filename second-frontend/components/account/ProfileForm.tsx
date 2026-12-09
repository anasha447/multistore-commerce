"use client";

// The rider's own details: first and last name (asked at sign-up) and a phone number. The email is the sign-in and
// is shown, not edited here.
import { useId, useState } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { UserResponse } from "@/lib/api";

export function ProfileForm({ user }: { user: UserResponse }) {
  const id = useId();
  const router = useRouter();
  const [form, setForm] = useState({ firstName: user.firstName ?? "", lastName: user.lastName ?? "", phone: user.phone ?? "" });
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);
  const [busy, setBusy] = useState(false);

  const set = (k: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) => {
    setSaved(false);
    setForm((f) => ({ ...f, [k]: e.target.value }));
  };

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setSaved(false);
    if (!form.firstName.trim() || !form.lastName.trim()) return setError("Enter your first and last name.");
    setBusy(true);
    try {
      await api.users.updateProfile({ firstName: form.firstName.trim(), lastName: form.lastName.trim(), phone: form.phone.trim() || null });
      setSaved(true);
      router.refresh();
    } catch (err) {
      setError(err instanceof ApiError && err.status === 400 ? "Check your details and try again." : "Couldn't save right now. Please try again.");
    } finally {
      setBusy(false);
    }
  };

  return (
    <form className="sv-form" onSubmit={submit} noValidate>
      <div className="sv-form-row">
        <label className="sv-field" htmlFor={`${id}-first`}>
          <span>First name</span>
          <input id={`${id}-first`} value={form.firstName} onChange={set("firstName")} autoComplete="given-name" maxLength={255} required />
        </label>
        <label className="sv-field" htmlFor={`${id}-last`}>
          <span>Last name</span>
          <input id={`${id}-last`} value={form.lastName} onChange={set("lastName")} autoComplete="family-name" maxLength={255} required />
        </label>
      </div>
      <div className="sv-form-row">
        <label className="sv-field" htmlFor={`${id}-email`}>
          <span>Email</span>
          <input id={`${id}-email`} type="email" value={user.email} readOnly aria-readonly="true" />
        </label>
        <label className="sv-field" htmlFor={`${id}-phone`}>
          <span>Phone (optional)</span>
          <input id={`${id}-phone`} type="tel" value={form.phone} onChange={set("phone")} autoComplete="tel" maxLength={50} />
        </label>
      </div>
      {error && (
        <p className="sv-error" role="alert">
          {error}
        </p>
      )}
      {saved && (
        <p className="sv-ok" role="status">
          Saved.
        </p>
      )}
      <div>
        <button className="btn btn-primary" type="submit" disabled={busy} style={{ minWidth: 180 }}>
          {busy ? "Saving…" : "Save"}
        </button>
      </div>
    </form>
  );
}
