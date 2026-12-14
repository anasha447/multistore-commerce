"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError, type FulfilmentProductResponse, type FulfilmentVariantResponse } from "@/lib/api";
import type { PodFilter, PodProducts } from "@/lib/server/fulfilment";
import { mediaUrl } from "@/lib/utils/media";
import { AdminPager } from "./AdminPager";
import { Modal } from "./Modal";
import { EmptyBlock, StatusBadge } from "./ui";

const FILTERS: { value: PodFilter; label: string }[] = [
  { value: "all", label: "All" },
  { value: "todo", label: "Needs linking" },
  { value: "done", label: "Fully linked" },
];

/** The console's Print on demand page (ADR-0024): one row per product, its variants' Qikink SKUs in a panel. */
export function PodView({ data, filter, search }: { data: PodProducts | null; filter: PodFilter; search: string }) {
  const router = useRouter();
  const [open, setOpen] = useState<FulfilmentProductResponse | null>(null);
  const [note, setNote] = useState<string | null>(null);

  useEffect(() => {
    if (!note) return;
    const t = setTimeout(() => setNote(null), 3500);
    return () => clearTimeout(t);
  }, [note]);

  const params = (next: { show?: PodFilter; q?: string }) => {
    const p = new URLSearchParams();
    const show = next.show ?? filter;
    const q = next.q ?? search;
    if (show !== "all") p.set("show", show);
    if (q) p.set("q", q);
    return p;
  };
  const href = (show: PodFilter) => {
    const qs = params({ show }).toString();
    return `/admin/pod${qs ? `?${qs}` : ""}`;
  };

  return (
    <div className="adm-content">
      {note && (
        <div role="status" className="pod-note">
          {note}
        </div>
      )}

      <div className="page-head">
        <div className="ttl">
          <p>
            Products Qikink prints and ships. Type the Qikink SKU of each size and colour; the next paid order goes to
            Qikink, no restart. A variant without one is shipped by us.
          </p>
        </div>
      </div>

      <div className="card">
        <div className="card-head">
          <h3>Products</h3>
          {data && <span className="sub">{data.total} {data.total === 1 ? "product" : "products"}</span>}
        </div>
        <div className="card-body" style={{ paddingBottom: 0 }}>
          <div className="dir-filters">
            <div className="filter-row" role="group" aria-label="Filter by link status">
              {FILTERS.map((f) => (
                <a key={f.value} className={`f-chip${filter === f.value ? " is-active" : ""}`} href={href(f.value)}>
                  {f.label}
                </a>
              ))}
            </div>
            <form className="pod-search" role="search" action="/admin/pod" method="get">
              {filter !== "all" && <input type="hidden" name="show" value={filter} />}
              <input
                className="text-input"
                type="search"
                name="q"
                defaultValue={search}
                maxLength={100}
                placeholder="Search by name or SKU"
                aria-label="Search products"
              />
            </form>
          </div>
        </div>

        {data === null ? (
          <EmptyBlock title="Print on demand is off">
            This store has no Qikink connection, so there is nothing to link.
          </EmptyBlock>
        ) : data.items.length === 0 ? (
          <EmptyBlock title={filter === "todo" && !search ? "Everything is linked" : "No products match"}>
            {filter === "todo" && !search ? "Every variant has its Qikink SKU." : "Try another filter or search."}
          </EmptyBlock>
        ) : (
          <div className="tbl-wrap">
            <table className="tbl">
              <thead>
                <tr>
                  <th aria-label="Image" />
                  <th>Product</th>
                  <th>Variations</th>
                  <th>Linked to Qikink</th>
                </tr>
              </thead>
              <tbody>
                {data.items.map((p) => (
                  <tr
                    key={p.productId}
                    className="is-link"
                    tabIndex={0}
                    role="button"
                    aria-label={`Link ${p.name}`}
                    onClick={() => setOpen(p)}
                    onKeyDown={(e) => e.key === "Enter" && setOpen(p)}
                  >
                    <td className="pod-thumb">
                      {/* eslint-disable-next-line @next/next/no-img-element -- small R2 thumbnails, as in the product editor */}
                      {p.imageUrl ? <img src={mediaUrl(p.imageUrl)} alt="" loading="lazy" /> : <span aria-hidden="true" />}
                    </td>
                    <td style={{ fontWeight: 600 }}>
                      {p.name}
                      {!p.active && (
                        <span style={{ marginLeft: 8 }}>
                          <StatusBadge value="INACTIVE" />
                        </span>
                      )}
                    </td>
                    <td className="mono" style={{ fontSize: 12.5 }}>{p.variants}</td>
                    <td><LinkBadge linked={p.linked} variants={p.variants} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {data && (
          <AdminPager
            page={data.page}
            totalPages={data.totalPages}
            total={data.total}
            size={data.size}
            basePath="/admin/pod"
            params={Object.fromEntries(params({}))}
          />
        )}
      </div>

      {open && (
        <LinkPanel
          product={open}
          onClose={() => setOpen(null)}
          onSaved={(message) => {
            setOpen(null);
            setNote(message);
            router.refresh();
          }}
        />
      )}
    </div>
  );
}

function LinkBadge({ linked, variants }: { linked: number; variants: number }) {
  if (variants === 0) return <StatusBadge value="INACTIVE" label="No variations" />;
  if (linked === 0) return <StatusBadge value="INACTIVE" label="Not linked" />;
  if (linked < variants) return <StatusBadge value="LOW" label={`${linked} of ${variants} · partly`} />;
  return <StatusBadge value="OK" label={`${linked} of ${variants} ✓`} />;
}

interface Row {
  variant: FulfilmentVariantResponse;
  qikinkSku: string;
  plain: boolean;
}

const SKU = /^[A-Za-z0-9._-]+$/;

/** A row's wanted change: a link, an unlink, or nothing. */
function change(r: Row): "link" | "unlink" | null {
  const typed = r.qikinkSku.trim();
  const was = r.variant.qikinkSku;
  if (!typed) return was ? "unlink" : null;
  return typed !== was || r.plain !== r.variant.plain ? "link" : null;
}

function LinkPanel({
  product,
  onClose,
  onSaved,
}: {
  product: FulfilmentProductResponse;
  onClose: () => void;
  onSaved: (message: string) => void;
}) {
  const [rows, setRows] = useState<Row[] | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [errors, setErrors] = useState<Record<number, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    let live = true;
    api.fulfilment
      .variants(product.productId)
      .then((vs) => live && setRows(vs.map((v) => ({ variant: v, qikinkSku: v.qikinkSku ?? "", plain: v.plain }))))
      .catch((e) => live && setLoadError(e instanceof ApiError ? e.message : "Couldn't load the variations."));
    return () => {
      live = false;
    };
  }, [product.productId]);

  const set = (id: number, patch: Partial<Row>) =>
    setRows((rs) => rs && rs.map((r) => (r.variant.variantId === id ? { ...r, ...patch } : r)));

  const changed = rows?.filter((r) => change(r) !== null) ?? [];

  const save = async () => {
    if (!rows) return;
    const wrong: Record<number, string> = {};
    for (const r of changed) {
      const typed = r.qikinkSku.trim();
      if (typed && (!SKU.test(typed) || typed.length > 60)) {
        wrong[r.variant.variantId] = "Letters, digits, dots, dashes and underscores only, up to 60.";
      }
    }
    setErrors(wrong);
    setFormError(null);
    if (Object.keys(wrong).length) return;

    setBusy(true);
    const failed: Record<number, string> = {};
    let linked = 0;
    let unlinked = 0;
    for (const r of changed) {
      try {
        if (change(r) === "unlink") {
          await api.fulfilment.unlink(r.variant.variantId);
          unlinked++;
        } else {
          await api.fulfilment.link(r.variant.variantId, { qikinkSku: r.qikinkSku.trim(), plain: r.plain });
          linked++;
        }
      } catch (e) {
        failed[r.variant.variantId] =
          e instanceof ApiError ? (e.fieldErrors?.qikinkSku ?? e.message) : "Couldn't save this one.";
      }
    }
    setBusy(false);
    if (Object.keys(failed).length) {
      setErrors(failed);
      setFormError("Some links were not saved; the others were.");
      return;
    }
    const parts = [linked && `${linked} linked`, unlinked && `${unlinked} unlinked`].filter(Boolean);
    onSaved(`${product.name}: ${parts.join(", ")}.`);
  };

  return (
    <Modal
      title={product.name}
      wide
      onClose={onClose}
      footer={
        <>
          <button className="btn btn-outline" type="button" onClick={onClose} disabled={busy}>
            Cancel
          </button>
          <button className="btn btn-primary" type="button" onClick={save} disabled={busy || !rows || changed.length === 0}>
            {busy ? "Saving…" : changed.length > 1 ? `Save ${changed.length} changes` : "Save"}
          </button>
        </>
      }
    >
      {formError && <p className="co-error">{formError}</p>}
      {loadError ? (
        <p className="co-error">{loadError}</p>
      ) : rows === null ? (
        <p className="muted">Loading variations…</p>
      ) : rows.length === 0 ? (
        <EmptyBlock title="No active variations">Add or switch on a variation in the catalog first.</EmptyBlock>
      ) : (
        <>
          <p className="muted pod-hint">
            The SKU from Qikink&apos;s <strong>My Products</strong>. Clear a field to ship that one yourself.
          </p>
          <div className="tbl-wrap">
            <table className="tbl pod-links">
              <thead>
                <tr>
                  <th>Variation</th>
                  <th>Our SKU</th>
                  <th>Qikink SKU</th>
                  <th title="A Qikink catalogue item sent without a print">Unprinted</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((r) => {
                  const id = r.variant.variantId;
                  const label = [r.variant.color, r.variant.size].filter(Boolean).join(" / ") || "Default";
                  return (
                    <tr key={id} className={change(r) ? "is-changed" : undefined}>
                      <td style={{ fontWeight: 600 }}>{label}</td>
                      <td className="mono" style={{ fontSize: 12 }}>{r.variant.sku}</td>
                      <td>
                        <input
                          className={`text-input pod-sku${errors[id] ? " has-err" : ""}`}
                          value={r.qikinkSku}
                          maxLength={60}
                          spellCheck={false}
                          autoComplete="off"
                          placeholder="Not linked"
                          aria-label={`Qikink SKU for ${label}`}
                          aria-invalid={errors[id] ? true : undefined}
                          onChange={(e) => set(id, { qikinkSku: e.target.value })}
                        />
                        {errors[id] && <div className="pod-err">{errors[id]}</div>}
                      </td>
                      <td>
                        <input
                          type="checkbox"
                          checked={r.plain}
                          disabled={!r.qikinkSku.trim()}
                          aria-label={`${label} is sent unprinted`}
                          onChange={(e) => set(id, { plain: e.target.checked })}
                        />
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </>
      )}
    </Modal>
  );
}
