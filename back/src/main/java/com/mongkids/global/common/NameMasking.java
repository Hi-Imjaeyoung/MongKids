package com.mongkids.global.common;

/**
 * 이름 가리기. 후기 작성자 표시(FR-014)와 상담 접수 알림 메일(FR-005)에서 함께 쓴다.
 */
public final class NameMasking {

	private NameMasking() {
	}

	/**
	 * 첫 글자만 남기고 나머지를 *로 가린다. 홍길동 → 홍**, 김철 → 김*, 한 글자 이름은 *.
	 */
	public static String mask(String name) {
		int[] codePoints = name.strip().codePoints().toArray();
		if (codePoints.length <= 1) {
			return "*";
		}
		return new String(codePoints, 0, 1) + "*".repeat(codePoints.length - 1);
	}
}
