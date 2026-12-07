package morrigan.server.util;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.FileImageOutputStream;

import morrigan.config.Config;
import morrigan.util.ChecksumHelper;
import morrigan.util.MimeType;

public class ImageResizer {

	public static MimeType FORMAT_TYPE = MimeType.JPG;
	private static final String FORMAT_NAME = "jpg";

	/**
	 * 1 = Maximum.
	 */
	private static final float QUALITY = 0.9f;

	private static final Object[] LOCK = new Object[0];

	public static File getCached(final String name, final long lastModMillis, final int size, final Config config) {
		final File outF = nameToOutputFile(name, size, config);
		if (outF.exists() && outF.lastModified() > lastModMillis) return outF;
		return null;
	}

	private static File nameToOutputFile(final String name, final int size, final Config config) {
		if (size < 16 || size > 1000) throw new IllegalArgumentException("Invalid size: " + size);
		return new File(config.getResizedDir(), ChecksumHelper.md5(name).toString(16) + "_" + size);
	}

	public static File resizeFile (final File inF, final int size, final Config config) throws IOException {
		if (!inF.exists()) throw new IllegalArgumentException("File does not exist: " + inF.getAbsolutePath());
		final File outF = nameToOutputFile(inF.getAbsolutePath(), size, config);
		if (outF.exists() && outF.lastModified() > inF.lastModified()) return outF;

		synchronized (LOCK) {
			return scaleImageToFile(ImageIO.read(inF), size, outF);
		}
	}

	public static File resizeFile(final InputStream is, final String name, final long lastModMillis, final int size, final Config config) throws IOException {
		final File outF = nameToOutputFile(name, size, config);
		if (outF.exists() && outF.lastModified() > lastModMillis) return outF;

		synchronized (LOCK) {
			return scaleImageToFile(ImageIO.read(is), size, outF);
		}
	}

	private static File scaleImageToFile (final BufferedImage inImg, final Integer size, final File outF) throws IOException {
		if (inImg.getWidth() < 1 || inImg.getHeight() < 1) throw new IllegalArgumentException("Image too small.");

		final int width, height;
		if (inImg.getWidth() == inImg.getHeight()) {
			width = size;
			height = size;
		}
		else if (inImg.getWidth() > inImg.getHeight()) {
			width = size;
			height = (int) (inImg.getHeight() * size / (double) inImg.getWidth());
		}
		else {
			width = (int) (inImg.getWidth() * size / (double) inImg.getHeight());
			height = size;
		}

		final BufferedImage outImg = scaleImage(inImg, width, height);
		writeImageViaTmpFile(outImg, outF);
		return outF;
	}

	private static BufferedImage scaleImage (final BufferedImage inImg, final int width, final int height) {
		final BufferedImage outImg = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = outImg.createGraphics();
		try {
			g.setComposite(AlphaComposite.Src);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.drawImage(inImg, 0, 0, width, height, Color.BLACK, null);
		}
		finally {
			g.dispose();
		}
		return outImg;
	}

	private static void writeImageViaTmpFile (final BufferedImage outImg, final File f) throws IOException {
		final File ftmp = new File(f.getAbsolutePath() + ".tmp");
		try {
			writeImageToFile(outImg, ftmp);
			if (!ftmp.renameTo(f)) throw new IOException("Failed to rename '" + ftmp.getAbsolutePath() + "' to '" + f.getAbsolutePath() + "'.");
		}
		finally {
			if (ftmp.exists()) ftmp.delete();
		}
	}

	private static void writeImageToFile (final BufferedImage outImg, final File f) throws IOException {
		final ImageWriter jpgWriter = ImageIO.getImageWritersByFormatName(FORMAT_NAME).next();
		try {
			final ImageWriteParam jpegParams = jpgWriter.getDefaultWriteParam();
			jpegParams.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			jpegParams.setCompressionQuality(QUALITY);

			final FileImageOutputStream ios = new FileImageOutputStream(f);
			try {
				jpgWriter.setOutput(ios);
				jpgWriter.write(null, new IIOImage(outImg, null, null), jpegParams);
			}
			finally {
				ios.close();
			}
		}
		finally {
			jpgWriter.dispose();
		}
	}

}
