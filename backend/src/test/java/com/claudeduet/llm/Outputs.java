package com.claudeduet.llm;

import java.time.ZonedDateTime;

/** A made-up email and model answers for it. */
final class Outputs {

	static final Email EMAIL = new Email("Lan <lan@example.com>", "Họp Alpha sáng mai",
			"Mời bạn họp từ 10:00\nđến 11:00 & mang theo <báo cáo>.",
			ZonedDateTime.parse("2026-12-24T08:30:00+07:00[Asia/Ho_Chi_Minh]"));

	static final String MEETING = """
			{"evidence_quote":"Mời bạn họp từ 10:00 đến 11:00","status":"ok","reason":"Ngày mai mới họp",
			"priority":"normal","summary":"Lan mời họp Alpha.","action":"Chuẩn bị báo cáo",
			"meeting":{"announced":true,"title":"Họp Alpha","date":"2026-12-25","start_time":"10:00",
			"end_time":"11:00","time_zone":"Asia/Ho_Chi_Minh"}}""";

	static final String NOTHING_FOUND = """
			{"evidence_quote":"unknown","status":"cannot_extract","reason":"unknown","priority":"unknown",
			"summary":"unknown","action":"unknown","meeting":{"announced":false,"title":"unknown",
			"date":"unknown","start_time":"unknown","end_time":"unknown","time_zone":"unknown"}}""";

	private Outputs() {
	}

}
