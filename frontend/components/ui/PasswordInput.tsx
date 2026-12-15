"use client";

// A password field with an eye on its right: open while the password can be read, closed while it is hidden.
import { useState, type ComponentProps } from "react";
import "./password-input.css";

export function PasswordInput({ startShown = false, ...input }: Omit<ComponentProps<"input">, "type"> & { startShown?: boolean }) {
  const [shown, setShown] = useState(startShown);
  return (
    <span className="pw-field">
      <input {...input} type={shown ? "text" : "password"} autoCapitalize="none" spellCheck={false} />
      {/* After the input in the markup, so a label around both still belongs to the input. */}
      <button
        type="button"
        className="pw-eye"
        aria-label="Show password"
        aria-pressed={shown}
        title={shown ? "Hide password" : "Show password"}
        onMouseDown={(e) => e.preventDefault()}
        onClick={() => setShown((s) => !s)}
      >
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          {shown ? (
            <>
              <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z" />
              <circle cx="12" cy="12" r="3" />
            </>
          ) : (
            <path d="M3 9.5c2 3 5.200 5 9 5s7-2 9-5M5.500 12.500 3.500 15M9.500 14.200 8.700 17.500M14.500 14.200l.8 3.300M18.500 12.500l2 2.500" />
          )}
        </svg>
      </button>
    </span>
  );
}
