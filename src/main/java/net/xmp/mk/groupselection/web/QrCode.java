package net.xmp.mk.groupselection.web;

import java.util.Map;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

/** Makes QR codes as SVG, so they stay sharp on a projector. */
public final class QrCode {

	static final int MAX_LENGTH = 500;

	private QrCode() {
	}

	public static String svg(final String text) {
		if (text == null || text.isBlank() || text.length() > MAX_LENGTH) {
			throw new IllegalArgumentException("The text must have 1 to " + MAX_LENGTH + " characters.");
		}
		final BitMatrix matrix;
		try {
			matrix = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0,
					Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 2,
							EncodeHintType.CHARACTER_SET, "UTF-8"));
		} catch (final WriterException e) {
			throw new IllegalArgumentException("Cannot make a QR code for this text.", e);
		}
		final int size = matrix.getWidth();
		final StringBuilder path = new StringBuilder();
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				if (matrix.get(x, y)) {
					path.append('M').append(x).append(',').append(y).append("h1v1h-1z");
				}
			}
		}
		return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 " + size + " " + size
				+ "\" shape-rendering=\"crispEdges\"><rect width=\"100%\" height=\"100%\" fill=\"#fff\"/><path fill=\"#000\" d=\""
				+ path + "\"/></svg>";
	}
}
