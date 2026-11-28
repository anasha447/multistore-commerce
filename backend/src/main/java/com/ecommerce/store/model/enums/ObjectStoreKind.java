package com.ecommerce.store.model.enums;

/** Where uploaded images are kept. */
public enum ObjectStoreKind {

	/** A folder on this computer: development and tests. */
	LOCAL,

	/** Cloudflare R2 over the S3 protocol: production. */
	R2

}
