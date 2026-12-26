package dk.digitalidentity.os2fildeling.util;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class CprUtil {

	private CprUtil() {
	}

	public static boolean isValid(String cpr) {
		if (cpr == null || cpr.length() != 10) {
			return false;
		}

		for (char c : cpr.toCharArray()) {
			if (!Character.isDigit(c)) {
				return false;
			}
		}

		int days = Integer.parseInt(cpr.substring(0, 2));
		int month = Integer.parseInt(cpr.substring(2, 4));

		if (days < 1 || days > 31) {
			return false;
		}

		if (month < 1 || month > 12) {
			return false;
		}

		return true;
	}

	public static String mask(String cpr) {
		if (cpr != null && cpr.length() > 6) {
			return cpr.substring(0, 6) + "-XXXX";
		}
		return "";
	}

	public static boolean isOver18(String cpr) {
		return getAge(cpr) >= 18;
	}

	public static long getAge(String cpr) {
		if (!isValid(cpr)) {
			return -1;
		}

		String day = cpr.substring(0, 2);
		String month = cpr.substring(2, 4);
		String yearString = cpr.substring(4, 6);
		int year = Integer.parseInt(yearString);

		switch (cpr.charAt(6)) {
			case '0':
			case '1':
			case '2':
			case '3':
				yearString = "19" + yearString;
				break;
			case '4':
			case '9':
				if (year <= 36) {
					yearString = "20" + yearString;
				} else {
					yearString = "19" + yearString;
				}
				break;
			case '5':
			case '6':
			case '7':
			case '8':
				if (year <= 57) {
					yearString = "20" + yearString;
				} else {
					yearString = "18" + yearString;
				}
				break;
			default:
				return -1;
		}

		String dateString = yearString + "-" + month + "-" + day;
		LocalDate date;
		try {
			date = LocalDate.parse(dateString);
		} catch (Exception e) {
			return -1;
		}

		return ChronoUnit.YEARS.between(date, LocalDate.now());
	}
}
