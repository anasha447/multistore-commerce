// Contact queries + newsletter subscribers (commercial-service). TS types only.

export const CONTACT_QUERY_STATUSES = ['OPEN', 'RESOLVED'] as const;
export type ContactQueryStatus = (typeof CONTACT_QUERY_STATUSES)[number];

export interface ContactQueryRequest {
  email: string;
  queryType: string;
  message: string;
}

export interface ContactQueryResponse {
  id: number;
  email: string;
  queryType: string;
  message: string;
  status: ContactQueryStatus;
  createdAt: string;
}

export interface SubscribeRequest {
  email: string;
}

/** Answer to a newsletter sign-up. It gives no code (`couponCode` is always null), and a repeat gets the same answer. */
export interface SubscribeResponse {
  email: string;
  couponCode: string | null;
  discountPercent: number;
  message: string;
}

/** Staff-facing subscriber row for the admin Contacts page. */
export interface SubscriberResponse {
  id: number;
  email: string;
  couponCode: string | null;
  createdAt: string;
}
