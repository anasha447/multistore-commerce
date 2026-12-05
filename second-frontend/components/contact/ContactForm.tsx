"use client";

import { useId, useState } from "react";
import { api, ApiError } from "@/lib/api";

const QUERIES = [
  "Where is my order?",
  "I want to return or exchange a product",
  "Amount deducted but no order confirmed",
  "I haven't received my refund",
  "Received incorrect product or size",
  "Received damaged product",
  "Helmet sizing help",
  "Something else",
];

/** The support form. It goes to the store's contact endpoint, where staff read and answer it from the admin's
 *  Contacts page; the email is how they reply. */
export function ContactForm() {
  const id = useId();
  const [email, setEmail] = useState("");
  const [queryType, setQueryType] = useState("");
  const [message, setMessage] = useState("");
  const [sent, setSent] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!/^\S+@\S+\.\S+$/.test(email)) return setError("Please enter a valid email so we can reply.");
    if (!queryType) return setError("Please choose what your message is about.");
    if (!message.trim()) return setError("Please tell us a bit more so we can help.");
    setSubmitting(true);
    try {
      await api.contact.submit({ email: email.trim(), queryType, message: message.trim() });
      setSent(true);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Couldn't send your message. Please try again.");
    } finally {
      setSubmitting(false);
    }
  };

  if (sent) {
    return (
      <p className="sv-ok" role="status">
        <b>{"// Message received"}</b>
        Thanks. We&apos;ll reply to {email.trim()} within 24 hours.
      </p>
    );
  }

  return (
    <form className="sv-form" onSubmit={submit} noValidate>
      <div className="sv-form-row">
        <label className="sv-field" htmlFor={`${id}-email`}>
          <span>Your email</span>
          <input id={`${id}-email`} type="email" value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="email" maxLength={254} required />
        </label>
        <label className="sv-field" htmlFor={`${id}-topic`}>
          <span>About</span>
          <select id={`${id}-topic`} value={queryType} onChange={(e) => setQueryType(e.target.value)} required>
            <option value="" disabled>
              Choose a topic
            </option>
            {QUERIES.map((q) => (
              <option key={q}>{q}</option>
            ))}
          </select>
        </label>
      </div>
      <label className="sv-field" htmlFor={`${id}-message`}>
        <span>Message</span>
        <textarea
          id={`${id}-message`}
          placeholder="Your order number helps us find it fast."
          value={message}
          onChange={(e) => setMessage(e.target.value)}
          maxLength={2000}
          required
        />
      </label>
      {error && (
        <p className="sv-error" role="alert">
          {error}
        </p>
      )}
      <div>
        <button className="btn btn-primary" type="submit" disabled={submitting} style={{ minWidth: 180 }}>
          {submitting ? "Sending…" : "Send message"}
        </button>
      </div>
    </form>
  );
}
