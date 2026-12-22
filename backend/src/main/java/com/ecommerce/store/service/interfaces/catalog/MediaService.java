package com.ecommerce.store.service.interfaces.catalog;

import java.util.Optional;

/** Uploaded images: re-encoded as WebP and kept in the object store. Slow and over the network: never inside a transaction. */
public interface MediaService {

	/**
	 * Decodes any readable image of at most 8 MB and 4096 px a side, stores it as WebP and answers its address,
	 * /media/&lt;store&gt;/&lt;32 hex&gt;.webp. One image is decoded at a time.
	 */
	String store(byte[] upload);

	/** The stored file of this store's address parts; empty when there is none. */
	Optional<byte[]> read(String store, String file);

	/** True for an address this store's uploads have. */
	boolean isOwn(String url);

	/** Removes a stored image. Meant for after the commit: a failure is logged, not thrown. */
	void remove(String url);

}
