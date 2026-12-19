/*
 * Copyright 2012 Kulikov Dmitriy
 * Copyright 2017-2018 Nikita Shakarun
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package javax.microedition.lcdui;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Rect;

import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.microedition.lcdui.game.Sprite;
import javax.microedition.shell.AppClassLoader;

import ru.playsoftware.j2meloader.util.PNGUtils;

public class Image {
	// NineKey HD sprites (spike): with an HD scale above 1, drawing surfaces are backed by a
	// bitmap that many times bigger, and artwork loaded from the game's files gets an upscaled
	// copy (made once, in the background) that is drawn in its place. Sizes the game sees stay
	// the game's own. Scale 1 (the default) leaves everything as before.
	private static int hdScale = 1;
	private static HdUpscaler hdUpscaler;
	private static ExecutorService hdExecutor;
	private static final java.util.concurrent.atomic.AtomicInteger hdPending = new java.util.concurrent.atomic.AtomicInteger();

	/** NineKey: pieces of artwork whose upscaled copy isn't made yet (queued or in progress). */
	public static int getHdPending() {
		return hdPending.get();
	}

	/** NineKey: makes the upscaled copy of a piece of artwork. Called on a background thread. */
	public interface HdUpscaler {
		/** {@code src} upscaled by exactly {@code scale}, or null to keep the original. */
		Bitmap upscale(Bitmap src, int scale);
	}

	/** NineKey: set before the game starts; scale 1 turns HD off. */
	public static void setHd(int scale, HdUpscaler upscaler) {
		hdScale = Math.max(1, scale);
		hdUpscaler = upscaler;
		if (hdScale > 1 && upscaler != null && hdExecutor == null) {
			hdExecutor = Executors.newSingleThreadExecutor(r -> {
				Thread t = new Thread(r, "NineKeyHd");
				t.setDaemon(true);
				t.setPriority(Thread.MIN_PRIORITY);
				return t;
			});
		}
	}

	/**
	 * NineKey: finds the upscaled copy of pixels a game draws itself ({@link Graphics#drawRGB});
	 * many games decode their own pictures and draw them that way, never as images.
	 */
	public interface HdPixels {
		/**
		 * The upscaled copy (exactly the HD scale) of {@code pixels} ({@code width}×{@code height},
		 * the caller's own copy, alpha already applied), or null to draw them as they are.
		 * {@code target} is the image drawn on and ({@code x}, {@code y}) the place (the game's
		 * translation included). Game thread.
		 */
		Bitmap find(int[] pixels, int width, int height, Object target, int x, int y);
	}

	private static HdPixels hdPixels;

	/** NineKey: set before the game starts, with {@link #setHd}; null turns it off. */
	public static void setHdPixels(HdPixels finder) {
		hdPixels = finder;
	}

	static HdPixels getHdPixels() {
		return hdScale > 1 ? hdPixels : null;
	}

	/**
	 * NineKey: told where each piece of artwork is drawn whole, so pieces a game lays edge to
	 * edge (one picture cut into parts) can get one upscaled copy together, without seams.
	 */
	public interface HdDraws {
		/** {@code piece} drawn whole on {@code target} at ({@code x}, {@code y}). Game thread; keep it quick. */
		void drawn(Image piece, Image target, int x, int y);
	}

	private static HdDraws hdDraws;

	/** NineKey: set before the game starts, with {@link #setHd}; null turns it off. */
	public static void setHdDraws(HdDraws listener) {
		hdDraws = listener;
	}

	/** NineKey: from {@link Graphics}, after {@code piece} is drawn whole at ({@code x}, {@code y}). */
	static void hdDrawn(Image piece, Image target, float x, float y) {
		HdDraws listener = hdDraws;
		if (listener == null || !piece.hdArtwork || target == null || x != (int) x || y != (int) y) return;
		listener.drawn(piece, target, (int) x, (int) y);
	}

	/** NineKey: runs work on the HD thread (where the upscaler runs), counted as pending art. */
	public static void runOnHdThread(Runnable work) {
		ExecutorService executor = hdExecutor;
		if (executor == null) return;
		hdPending.incrementAndGet();
		executor.execute(() -> {
			try {
				work.run();
			} catch (Throwable e) {
				android.util.Log.w("NineKeyHd", "HD work failed", e);
			} finally {
				hdPending.decrementAndGet();
			}
		});
	}

	private Bitmap bitmap;
	private Graphics graphics;
	private final Rect bounds;
	private boolean isBlackWhiteAlpha;
	/** Backing pixels per game pixel: above 1 for an HD drawing surface. */
	private final int pixelScale;
	/** The upscaled copy of this artwork, once made, and its scale. */
	private volatile Bitmap hdBitmap;
	private volatile int hdBitmapScale = 1;
	/** Artwork that gets an upscaled copy. */
	private volatile boolean hdArtwork;
	/** Its copy is a part of a joined picture's; its own copy, if made later, isn't used. */
	private volatile boolean hdJoined;

	/** NineKey: {@code hd} (this artwork at the HD scale, cut from a joined picture) is drawn from now on. */
	public void setJoinedHd(Bitmap hd) {
		hdJoined = true;
		hdBitmapScale = hdScale;
		hdBitmap = hd;
	}

	public Image(Bitmap bitmap) {
		this(bitmap, 1);
	}

	Image(Bitmap bitmap, int pixelScale) {
		if (bitmap == null) {
			throw new NullPointerException();
		}
		this.bitmap = bitmap;
		this.pixelScale = pixelScale;
		bounds = new Rect(0, 0, bitmap.getWidth() / pixelScale, bitmap.getHeight() / pixelScale);
	}

	public Bitmap getBitmap() {
		return bitmap;
	}

	/** NineKey: backing pixels per game pixel of {@link #getBitmap()}. */
	public int getPixelScale() {
		return pixelScale;
	}

	/** NineKey: the backing bitmap's whole area (the game's size times the pixel scale). */
	public Rect getPixelBounds() {
		return new Rect(0, 0, bounds.right * pixelScale, bounds.bottom * pixelScale);
	}

	/** NineKey: the bitmap to draw: the upscaled copy once it's made, otherwise the backing one. */
	Bitmap getDrawBitmap() {
		Bitmap hd = hdBitmap;
		return hd != null ? hd : bitmap;
	}

	/** NineKey: pixels per game pixel of {@code drawBitmap}, from {@link #getDrawBitmap()}. */
	int getDrawScale(Bitmap drawBitmap) {
		return drawBitmap == bitmap ? pixelScale : hdBitmapScale;
	}

	/** NineKey: artwork from the game's files gets its upscaled copy made in the background. */
	private Image asArtwork() {
		HdUpscaler upscaler = hdUpscaler;
		int scale = hdScale;
		if (scale > 1 && upscaler != null && pixelScale == 1) {
			hdArtwork = true;
			hdPending.incrementAndGet();
			hdExecutor.execute(() -> {
				try {
					Bitmap hd = upscaler.upscale(bitmap, scale);
					if (hd != null && !hdJoined) {
						hdBitmapScale = scale;
						hdBitmap = hd;
					}
				} catch (Throwable e) {
					android.util.Log.w("NineKeyHd", "upscale failed", e);
				} finally {
					hdPending.decrementAndGet();
				}
			});
		}
		return this;
	}

	public static Image createImage(int width, int height) {
		return createImage(width, height, Color.WHITE);
	}

	public static Image createImage(int width, int height, int argb) {
		int scale = hdScale;
		Bitmap bitmap = Bitmap.createBitmap(width * scale, height * scale, Bitmap.Config.ARGB_8888);
		if (argb != 0) bitmap.eraseColor(argb);
		return new Image(bitmap, scale);
	}

	public static Image createImage(String resname) throws IOException {
		Bitmap b;
		try (InputStream stream = AppClassLoader.getResourceAsStream(null, resname)) {
			if (stream == null) {
				throw new IOException("Can't read image: " + resname);
			}
			b = PNGUtils.getFixedBitmap(stream);
		}
		if (b == null) {
			throw new IOException("Can't decode image: " + resname);
		}
		return new Image(b).asArtwork();
	}

	public static Image createImage(InputStream stream) throws IOException {
		Bitmap b = PNGUtils.getFixedBitmap(stream);
		if (b == null) {
			throw new IOException("Can't decode image");
		}
		return new Image(b).asArtwork();
	}

	public static Image createImage(byte[] imageData, int imageOffset, int imageLength) {
		Bitmap b = PNGUtils.getFixedBitmap(imageData, imageOffset, imageLength);
		if (b == null) {
			throw new IllegalArgumentException("Can't decode image");
		}
		return new Image(b).asArtwork();
	}

	public static Image createImage(Image image, int x, int y, int width, int height, int transform) {
		int s = image.pixelScale;
		Matrix m = transform == 0 ? null : Sprite.transformMatrix(transform, width * s / 2.0f, height * s / 2.0f);
		Image region = new Image(Bitmap.createBitmap(image.bitmap, x * s, y * s, width * s, height * s, m, false), s);
		return image.hdBitmap != null || image.isArtworkSource() ? region.asArtwork() : region;
	}

	/** NineKey: an image whose pieces are artwork too (it was loaded from the game's files). */
	private boolean isArtworkSource() {
		return pixelScale == 1 && !bitmap.isMutable() && hdScale > 1;
	}

	public static Image createImage(Image source) {
		if (source.isMutable())
			return new Image(Bitmap.createBitmap(source.bitmap), source.pixelScale);
		return source;
	}

	public static Image createRGBImage(int[] rgb, int width, int height, boolean processAlpha) {
		if (!processAlpha) {
			final int length = width * height;
			int[] tmp = new int[length];
			for (int i = 0; i < length; i++) {
				tmp[i] = rgb[i] | 0xFF000000;
			}
			rgb = tmp;
		}
		return new Image(Bitmap.createBitmap(rgb, width, height, Bitmap.Config.ARGB_8888)).asArtwork();
	}

	public Graphics getGraphics() {
		return new Graphics(this);
	}

	public boolean isMutable() {
		return bitmap.isMutable();
	}

	public int getWidth() {
		return bounds.right;
	}

	public int getHeight() {
		return bounds.bottom;
	}

	public void getRGB(int[] rgbData, int offset, int scanlength, int x, int y, int width, int height) {
		int s = pixelScale;
		if (s == 1) {
			bitmap.getPixels(rgbData, offset, scanlength, x, y, width, height);
			return;
		}
		// NineKey: one backing pixel (the middle one) for each game pixel.
		int[] row = new int[width * s];
		for (int j = 0; j < height; j++) {
			bitmap.getPixels(row, 0, width * s, x * s, (y + j) * s + s / 2, width * s, 1);
			int d = offset + j * scanlength;
			for (int i = 0; i < width; i++) {
				rgbData[d + i] = row[i * s + s / 2];
			}
		}
	}

	void copyTo(Image dst) {
		dst.getSingleGraphics().getCanvas().drawBitmap(bitmap, getPixelBounds(), bounds, null);
	}

	void copyTo(Image dst, int x, int y) {
		Rect r = new Rect(x, y, x + bounds.right, y + bounds.bottom);
		dst.getSingleGraphics().getCanvas().drawBitmap(bitmap, getPixelBounds(), r, null);
	}

	public Graphics getSingleGraphics() {
		if (graphics == null) {
			graphics = getGraphics();
		}
		return graphics;
	}

	void setSize(int width, int height) {
		int s = pixelScale;
		if (width * s > bitmap.getWidth() || height * s > bitmap.getHeight()) {
			Bitmap b = bitmap;
			bitmap = Bitmap.createBitmap(width * s, height * s, Bitmap.Config.ARGB_8888);
			bounds.right = width;
			bounds.bottom = height;
			if (graphics != null) {
				graphics.reset(0, 0, width, height);
				graphics.getCanvas().drawBitmap(b, new Rect(0, 0, b.getWidth(), b.getHeight()),
						new Rect(0, 0, b.getWidth() / s, b.getHeight() / s), null);
			}
		} else {
			bounds.right = width;
			bounds.bottom = height;
			if (graphics != null) {
				graphics.reset(0, 0, width, height);
			}
		}
	}

	public Rect getBounds() {
		return bounds;
	}

	public boolean isBlackWhiteAlpha() {
		return isBlackWhiteAlpha;
	}

	public void setBlackWhiteAlpha(boolean blackWhiteAlpha) {
		isBlackWhiteAlpha = blackWhiteAlpha;
	}
}
