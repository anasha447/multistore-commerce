package com.ecommerce.store.service.impl.catalog;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import java.util.regex.Pattern;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import com.ecommerce.store.config.StoreProperties;
import com.ecommerce.store.config.media.ObjectStore;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.service.interfaces.catalog.MediaService;

@Slf4j
@Service
@RequiredArgsConstructor
class MediaServiceImpl implements MediaService {

	static final int MAX_BYTES = 8 * 1024 * 1024;

	static final int MAX_SIDE = 4096;

	private static final float QUALITY = 0.82f;

	private static final Pattern FILE = Pattern.compile("[0-9a-f]{32}\\.webp");

	private static final SecureRandom RANDOM = new SecureRandom();

	/** A 4096 px image needs about 64 MB while it is decoded: one at a time per app (ARCHITECTURE). */
	private final Semaphore decoding = new Semaphore(1, true);

	/** How many decodes ran at once, at most: read by a test. */
	final java.util.concurrent.atomic.AtomicInteger busy = new java.util.concurrent.atomic.AtomicInteger();

	final java.util.concurrent.atomic.AtomicInteger mostAtOnce = new java.util.concurrent.atomic.AtomicInteger();

	private final ObjectStore objects;

	private final StoreProperties store;

	@Override
	public String store(byte[] upload) {
		if (upload == null || upload.length == 0) {
			throw ApiException.badRequest("No image file was provided.");
		}
		if (upload.length > MAX_BYTES) {
			throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "Image exceeds the 8 MB upload limit.", null);
		}
		byte[] webp = withOneDecodeAtATime(() -> encode(decode(upload)));
		String file = HexFormat.of().formatHex(randomBytes()) + ".webp";
		try {
			objects.put(store.id() + "/" + file, webp, "image/webp");
		}
		catch (ObjectStore.ObjectStoreException ex) {
			log.error("An image could not be stored", ex);
			throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Could not store the image. Please try again.", null);
		}
		return "/media/" + store.id() + "/" + file;
	}

	@Override
	public Optional<byte[]> read(String storeId, String file) {
		if (!store.id().equals(storeId) || !FILE.matcher(file).matches()) {
			return Optional.empty();
		}
		return objects.get(storeId + "/" + file);
	}

	@Override
	public boolean isOwn(String url) {
		String prefix = "/media/" + store.id() + "/";
		return url != null && url.startsWith(prefix) && FILE.matcher(url.substring(prefix.length())).matches();
	}

	@Override
	public void remove(String url) {
		if (!isOwn(url)) {
			return;
		}
		try {
			objects.delete(url.substring("/media/".length()));
		}
		catch (RuntimeException ex) {
			log.warn("A stored image could not be removed: {}", url, ex);
		}
	}

	private static BufferedImage decode(byte[] upload) {
		try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(upload))) {
			Iterator<ImageReader> readers = (input == null) ? null : ImageIO.getImageReaders(input);
			if (readers == null || !readers.hasNext()) {
				throw unsupported();
			}
			ImageReader reader = readers.next();
			try {
				reader.setInput(input, true, true);
				// the size is in the header: a huge image is refused before it is decoded
				if (reader.getWidth(0) > MAX_SIDE || reader.getHeight(0) > MAX_SIDE) {
					throw ApiException.badRequest("Image exceeds 4096 pixels on a side.");
				}
				return reader.read(0);
			}
			finally {
				reader.dispose();
			}
		}
		catch (IOException | RuntimeException ex) {
			if (ex instanceof ApiException api) {
				throw api;
			}
			throw unsupported();
		}
	}

	private static byte[] encode(BufferedImage image) {
		BufferedImage plain = plain(image);
		ImageWriter writer = ImageIO.getImageWritersByMIMEType("image/webp").next();
		ImageWriteParam param = writer.getDefaultWriteParam();
		param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
		for (String type : param.getCompressionTypes()) {
			if (type.equalsIgnoreCase("lossy")) {
				param.setCompressionType(type);
			}
		}
		param.setCompressionQuality(QUALITY);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
			writer.setOutput(output);
			writer.write(null, new IIOImage(plain, null, null), param);
		}
		catch (IOException ex) {
			throw unsupported();
		}
		finally {
			writer.dispose();
		}
		return bytes.toByteArray();
	}

	/** Indexed, grey or odd colour models become plain RGB, with alpha when the image has some. */
	private static BufferedImage plain(BufferedImage image) {
		boolean alpha = image.getColorModel().hasAlpha();
		int type = alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
		if (image.getType() == type) {
			return image;
		}
		BufferedImage copy = new BufferedImage(image.getWidth(), image.getHeight(), type);
		copy.getGraphics().drawImage(image, 0, 0, null);
		return copy;
	}

	private byte[] withOneDecodeAtATime(java.util.function.Supplier<byte[]> work) {
		decoding.acquireUninterruptibly();
		try {
			mostAtOnce.accumulateAndGet(busy.incrementAndGet(), Math::max);
			return work.get();
		}
		finally {
			busy.decrementAndGet();
			decoding.release();
		}
	}

	private static byte[] randomBytes() {
		byte[] bytes = new byte[16];
		RANDOM.nextBytes(bytes);
		return bytes;
	}

	private static ApiException unsupported() {
		return new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported or corrupt image file. Upload a PNG, JPEG, or WebP.", null);
	}

}
