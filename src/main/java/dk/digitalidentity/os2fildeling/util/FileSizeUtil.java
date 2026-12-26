package dk.digitalidentity.os2fildeling.util;

import org.springframework.stereotype.Component;

@Component("fileSizeUtil")
public final class FileSizeUtil {

	private FileSizeUtil() {
	}

	public static String format(long bytes) {
		if (bytes < 1024) return bytes + " B";
		int exp = (int) (Math.log(bytes) / Math.log(1024));
		String pre = "KMGTPE".charAt(exp - 1) + "";
		return String.format("%.1f %sB", bytes / Math.pow(1024, exp), pre);
	}
}
