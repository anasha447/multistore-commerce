package com.ecommerce.store.config.media;

import java.util.Optional;

/** Stored files by key. Every call may go over the network: never inside a database transaction. */
public interface ObjectStore {

	/** Fails with ObjectStoreException when the file could not be stored. */
	void put(String key, byte[] content, String contentType);

	Optional<byte[]> get(String key);

	void delete(String key);

	class ObjectStoreException extends RuntimeException {

		public ObjectStoreException(String message, Throwable cause) {
			super(message, cause);
		}

	}

}
